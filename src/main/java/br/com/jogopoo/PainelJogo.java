package br.com.jogopoo;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Frame;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Polygon;
import java.awt.RadialGradientPaint;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import javax.swing.AbstractAction;
import javax.swing.ActionMap;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.Icon;
import javax.swing.JColorChooser;
import javax.swing.InputMap;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.SwingUtilities;
import javax.swing.KeyStroke;
import javax.swing.Timer;

/**
 * Coordena os estados da partida, os controles Swing e o desenho do tabuleiro.
 */
public class PainelJogo extends JPanel {
    private static final long serialVersionUID = 1L;

    // Geometria do tabuleiro e intervalos de animação/movimento.
    private static final int LARGURA_MINIMA_JANELA = 600;
    private static final int ALTURA_CABECALHO = 64;
    private static final int INTERVALO_RENDERIZACAO_MS = 16;
    private static final long PASSO_MOVIMENTO_NS = 120_000_000L;
    private static final long PASSO_TURBO_NS = 75_000_000L;
    private static final long PASSO_LENTO_NS = 180_000_000L;
    private static final long DURACAO_PODER_NS = 5_000_000_000L;
    private static final long DURACAO_ENTRADA_NS = 650_000_000L;
    private static final long DURACAO_FEEDBACK_NS = 450_000_000L;
    private static final Rectangle BOTAO_COR = new Rectangle(216, 14, 71, 36);
    private static final Rectangle BOTAO_AMBIENTE = new Rectangle(292, 14, 71, 36);
    private static final Rectangle BOTAO_FORMATO = new Rectangle(368, 14, 71, 36);

    // Paleta compartilhada pelo fundo, tabuleiro, cartões e textos.
    private static final Color FUNDO = new Color(11, 18, 32);
    private static final Color CABECALHO = new Color(15, 23, 42);
    private static final Color TABULEIRO = new Color(17, 27, 46);
    private static final Color TEXTO = new Color(226, 232, 240);
    private static final Color TEXTO_SECUNDARIO = new Color(148, 163, 184);
    private static final Color DESTAQUE = new Color(74, 222, 128);
    private static final Color CARTAO = new Color(20, 31, 51);

    // O timer dirige a atualização na EDT; o movimento usa um intervalo próprio.
    private final Timer temporizador = new Timer(INTERVALO_RENDERIZACAO_MS, event -> atualizarJogo());
    // A referência ao tipo base permite desenhar subclasses por despacho polimórfico.
    private final List<ElementoJogo> elementos = new ArrayList<>();
    private final JButton botaoCor = criarBotaoCor();
    private final JButton botaoAmbiente = criarBotaoAmbiente();
    private final JButton botaoFormato = criarBotaoFormato();
    private final JButton botaoAcao = criarBotaoAcao();

    // Estado e dados da partida atual.
    private Cobrinha cobrinha;
    private Comida comida;
    private Estado estado = Estado.INICIO;
    private int pontuacao;
    private boolean venceu;
    private Color corSelecionada = Cobrinha.COR_PADRAO;
    private Cobrinha.Formato formatoSelecionado = Cobrinha.Formato.ARREDONDADO;
    private Ambiente ambiente = Ambiente.ILHA;
    private Mapa mapaSelecionado = Mapa.MEDIO;
    private Color corFundoTabuleiro = ambiente.corFundo;
    private Rectangle botaoIniciar;

    // Referências temporais para movimento interpolado e feedback visual.
    private long ultimoQuadroNs;
    private long tempoAcumuladoNs;
    private long inicioEntradaNs;
    private long inicioFeedbackPontuacaoNs;
    private long turboRestanteNs;
    private long lentoRestanteNs;
    private long multiplicadorRestanteNs;
    private boolean escudoAtivo;

    public PainelJogo() {
        // Configura o tabuleiro, controles acessíveis e atualizações da tela inicial.
        setLayout(new BorderLayout());
        setBackground(FUNDO);
        atualizarTamanhoPainel();
        setLayout(null);
        add(botaoCor);
        add(botaoAmbiente);
        add(botaoFormato);
        add(botaoAcao);
        configurarBotaoSeletor(botaoCor, BOTAO_COR);
        botaoCor.setToolTipText("Escolher cor da cobrinha");
        botaoCor.getAccessibleContext().setAccessibleName("Trocar cor da cobrinha");

        configurarBotaoSeletor(botaoAmbiente, BOTAO_AMBIENTE);
        atualizarDescricaoAmbiente();

        configurarBotaoSeletor(botaoFormato, BOTAO_FORMATO);
        atualizarDescricaoFormato();

        botaoAcao.setBounds(139, 400, 322, 37);
        botaoAcao.setOpaque(false);
        botaoAcao.setContentAreaFilled(false);
        botaoAcao.setBorderPainted(false);
        botaoAcao.setFocusPainted(false);
        botaoAcao.setFocusable(true);
        botaoAcao.setVisible(false);
        botaoAcao.setToolTipText("Começar ou reiniciar a partida");
        botaoAcao.getAccessibleContext().setAccessibleName("Começar ou reiniciar partida");
        botaoAcao.addActionListener(event -> iniciarOuReiniciar());

        configurarTeclas();
        setFocusable(true);
        setToolTipText("Use as setas, W A S D, P ou Espa\u00e7o para jogar.");
        getAccessibleContext().setAccessibleDescription(
                "Jogo da cobrinha. Use setas ou W A S D para mover.");
        inicioEntradaNs = System.nanoTime();
        ultimoQuadroNs = inicioEntradaNs;
        temporizador.start();
    }

    private JButton criarBotaoCor() {
        JButton botao = new JButton();
        botao.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        configurarBotaoSeletor(botao, BOTAO_COR);
        botao.setToolTipText("Escolher cor da cobrinha");
        botao.getAccessibleContext().setAccessibleName("Escolher cor da cobrinha");
        botao.addActionListener(event -> mostrarPaletaCores(
                botao,
                new Color[] {
                    new Color(74, 222, 128),
                    new Color(56, 189, 248),
                    new Color(250, 204, 21),
                    new Color(244, 114, 182),
                    new Color(192, 132, 252),
                    new Color(248, 113, 113),
                    new Color(241, 245, 249),
                    new Color(249, 115, 22)
                },
                corSelecionada,
                "Escolher outra cor para a cobrinha",
                cor -> aplicarCorCobrinha(cor)));
        return botao;
    }

    private JButton criarBotaoAmbiente() {
        JButton botao = new JButton();
        botao.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        configurarBotaoSeletor(botao, BOTAO_AMBIENTE);
        botao.addActionListener(event -> mostrarAmbientes(botao));
        return botao;
    }

    private JButton criarBotaoFormato() {
        JButton botao = new JButton();
        botao.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        configurarBotaoSeletor(botao, BOTAO_FORMATO);
        botao.addActionListener(event -> mostrarFormatos(botao));
        return botao;
    }

    private void configurarBotaoSeletor(JButton botao, Rectangle limites) {
        botao.setBounds(limites);
        botao.setOpaque(false);
        botao.setContentAreaFilled(false);
        botao.setBorderPainted(false);
        botao.setFocusPainted(false);
        botao.setFocusable(true);
    }

    private JButton criarBotaoAcao() {
        JButton botao = new JButton();
        botao.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        return botao;
    }

    private void aplicarCorCobrinha(Color cor) {
        if (!configuracoesDisponiveis()) {
            return;
        }
        corSelecionada = cor;
        if (cobrinha != null) {
            cobrinha.definirCor(cor);
        }
        repaint();
    }

    private void mostrarAmbientes(JButton ancora) {
        if (!configuracoesDisponiveis()) {
            return;
        }
        JPopupMenu menu = new JPopupMenu();
        ButtonGroup grupo = new ButtonGroup();
        for (Ambiente opcao : Ambiente.values()) {
            JRadioButtonMenuItem item = new JRadioButtonMenuItem(
                    opcao.emoji + "  " + opcao.nome,
                    new AmostraCor(opcao.corDestaque),
                    opcao == ambiente);
            item.setEnabled(configuracoesDisponiveis());
            item.addActionListener(event -> {
                if (!configuracoesDisponiveis()) {
                    return;
                }
                ambiente = opcao;
                corFundoTabuleiro = opcao.corFundo;
                atualizarDescricaoAmbiente();
                repaint();
            });
            grupo.add(item);
            menu.add(item);
        }
        menu.addSeparator();
        JMenu menuMapa = new JMenu("\uD83D\uDDFA\uFE0F  Mapa: " + mapaSelecionado.rotulo);
        menuMapa.setIcon(new AmostraMapa(mapaSelecionado));
        menuMapa.setToolTipText("O tamanho pode ser alterado fora da partida.");
        ButtonGroup grupoMapa = new ButtonGroup();
        boolean podeAlterarMapa = configuracoesDisponiveis();
        menuMapa.setEnabled(podeAlterarMapa);
        for (Mapa mapa : Mapa.values()) {
            JRadioButtonMenuItem item = new JRadioButtonMenuItem(
                    mapa.emoji + "  " + mapa.nome
                            + " (" + mapa.colunas + " x " + mapa.linhas + ")",
                    new AmostraMapa(mapa),
                    mapa == mapaSelecionado);
            item.setEnabled(podeAlterarMapa);
            item.addActionListener(event -> selecionarMapa(mapa));
            grupoMapa.add(item);
            menuMapa.add(item);
        }
        menu.add(menuMapa);
        menu.show(ancora, 0, ancora.getHeight());
    }

    private void selecionarMapa(Mapa mapa) {
        if (!configuracoesDisponiveis() || mapa == mapaSelecionado) {
            return;
        }

        mapaSelecionado = mapa;
        if (estado == Estado.FIM) {
            estado = Estado.INICIO;
            cobrinha = null;
            comida = null;
            pontuacao = 0;
            venceu = false;
        }

        atualizarTamanhoPainel();
        inicioEntradaNs = System.nanoTime();
        ultimoQuadroNs = inicioEntradaNs;
        tempoAcumuladoNs = 0;
        temporizador.start();
        atualizarDescricaoAmbiente();
        repaint();
    }

    private void atualizarTamanhoPainel() {
        int largura = Math.max(
                LARGURA_MINIMA_JANELA, mapaSelecionado.colunas * tamanhoCelula());
        int altura = mapaSelecionado.linhas * tamanhoCelula() + ALTURA_CABECALHO;
        setPreferredSize(new Dimension(largura, altura));
        revalidate();

        java.awt.Window janela = SwingUtilities.getWindowAncestor(this);
        if (janela instanceof Frame) {
            ((Frame) janela).pack();
            janela.setLocationRelativeTo(null);
        }
    }

    private int larguraTabuleiro() {
        return mapaSelecionado.colunas * tamanhoCelula();
    }

    private int alturaTabuleiro() {
        return mapaSelecionado.linhas * tamanhoCelula();
    }

    private int tamanhoCelula() {
        return mapaSelecionado.tamanhoCelula;
    }

    private int margemHorizontalTabuleiro() {
        return Math.max(0, (getWidth() - larguraTabuleiro()) / 2);
    }

    private boolean configuracoesDisponiveis() {
        return estado == Estado.INICIO || estado == Estado.FIM;
    }

    private void atualizarEstadoSeletores() {
        boolean disponiveis = configuracoesDisponiveis();
        botaoCor.setEnabled(disponiveis);
        botaoAmbiente.setEnabled(disponiveis);
        botaoFormato.setEnabled(disponiveis);
        atualizarDescricaoAmbiente();
        atualizarDescricaoFormato();
        botaoCor.setToolTipText(disponiveis
                ? "Escolher cor da cobrinha."
                : "A cor só pode ser alterada fora da partida.");
    }

    private void mostrarFormatos(JButton ancora) {
        if (!configuracoesDisponiveis()) {
            return;
        }
        JPopupMenu menu = new JPopupMenu();
        ButtonGroup grupo = new ButtonGroup();
        for (Cobrinha.Formato formato : Cobrinha.Formato.values()) {
            JRadioButtonMenuItem item = new JRadioButtonMenuItem(
                    formato.getEmoji() + "  " + formato.getNome(),
                    new AmostraFormato(formato, corSelecionada),
                    formato == formatoSelecionado);
            item.addActionListener(event -> {
                if (!configuracoesDisponiveis()) {
                    return;
                }
                formatoSelecionado = formato;
                if (cobrinha != null) {
                    cobrinha.definirFormato(formato);
                }
                atualizarDescricaoFormato();
                repaint();
            });
            grupo.add(item);
            menu.add(item);
        }
        menu.show(ancora, 0, ancora.getHeight());
    }

    private void mostrarPaletaCores(
            JButton ancora,
            Color[] cores,
            Color corAtual,
            String tituloCorPersonalizada,
            Consumer<Color> aplicarCor) {
        if (!configuracoesDisponiveis()) {
            return;
        }
        JPopupMenu menu = new JPopupMenu();
        JPanel amostras = new JPanel(new GridLayout(2, 4, 5, 5));
        amostras.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        for (Color cor : cores) {
            JButton amostra = new JButton(new AmostraCor(cor));
            amostra.setMargin(new Insets(3, 3, 3, 3));
            amostra.setToolTipText(String.format(
                    "#%02X%02X%02X", cor.getRed(), cor.getGreen(), cor.getBlue()));
            amostra.getAccessibleContext().setAccessibleName(
                    "Selecionar cor " + amostra.getToolTipText());
            amostra.addActionListener(event -> {
                menu.setVisible(false);
                aplicarCor.accept(cor);
            });
            amostras.add(amostra);
        }
        menu.add(amostras);
        menu.addSeparator();
        JMenuItem personalizada = new JMenuItem("Escolher outra cor...");
        personalizada.addActionListener(event ->
                escolherCorPersonalizada(menu, tituloCorPersonalizada, corAtual, aplicarCor));
        menu.add(personalizada);
        menu.show(ancora, 0, ancora.getHeight());
    }

    private void escolherCorPersonalizada(
            JPopupMenu menu, String titulo, Color corAtual, Consumer<Color> aplicarCor) {
        if (!configuracoesDisponiveis()) {
            return;
        }
        menu.setVisible(false);
        Color novaCor = JColorChooser.showDialog(this, titulo, corAtual);
        if (novaCor != null) {
            aplicarCor.accept(novaCor);
        }
    }

    private void atualizarDescricaoAmbiente() {
        botaoAmbiente.setToolTipText("Ambiente: " + ambiente.nome
                + ". Mapa: " + mapaSelecionado.rotulo
                + (configuracoesDisponiveis()
                        ? ". Clique para trocar."
                        : ". Alterações disponíveis fora da partida."));
        botaoAmbiente.getAccessibleContext().setAccessibleName(
                "Escolher ambiente e tamanho do mapa. Ambiente atual: " + ambiente.nome
                        + ". Mapa " + mapaSelecionado.nome + ".");
    }

    private void atualizarDescricaoFormato() {
        botaoFormato.setToolTipText("Formato atual: "
                + formatoSelecionado.getNome()
                + (configuracoesDisponiveis()
                        ? ". Clique para trocar."
                        : ". Alterações disponíveis fora da partida."));
        botaoFormato.getAccessibleContext().setAccessibleName(
                "Escolher formato da cobrinha. Formato atual: "
                        + formatoSelecionado.getNome());
    }

    private void configurarTeclas() {
        // Associa setas/WASD ao movimento e atalhos dedicados a iniciar e pausar.
        associarTecla(KeyEvent.VK_UP, "cima", () -> mudarDirecao(Cobrinha.Direcao.CIMA));
        associarTecla(KeyEvent.VK_W, "cimaW", () -> mudarDirecao(Cobrinha.Direcao.CIMA));
        associarTecla(KeyEvent.VK_DOWN, "baixo", () -> mudarDirecao(Cobrinha.Direcao.BAIXO));
        associarTecla(KeyEvent.VK_S, "baixoS", () -> mudarDirecao(Cobrinha.Direcao.BAIXO));
        associarTecla(KeyEvent.VK_LEFT, "esquerda", () -> mudarDirecao(Cobrinha.Direcao.ESQUERDA));
        associarTecla(KeyEvent.VK_A, "esquerdaA", () -> mudarDirecao(Cobrinha.Direcao.ESQUERDA));
        associarTecla(KeyEvent.VK_RIGHT, "direita", () -> mudarDirecao(Cobrinha.Direcao.DIREITA));
        associarTecla(KeyEvent.VK_D, "direitaD", () -> mudarDirecao(Cobrinha.Direcao.DIREITA));
        associarTecla(KeyEvent.VK_SPACE, "iniciar", this::iniciarOuReiniciar);
        associarTecla(KeyEvent.VK_ENTER, "iniciarEnter", this::iniciarOuReiniciar);
        associarTecla(KeyEvent.VK_P, "pausar", this::pausarOuRetomar);
        associarTecla(KeyEvent.VK_ESCAPE, "pausarEscape", this::pausarOuRetomar);
    }

    private void associarTecla(int tecla, String nome, Runnable acao) {
        // Usa key bindings para manter os atalhos ativos mesmo com foco nos botões.
        InputMap entrada = getInputMap(WHEN_IN_FOCUSED_WINDOW);
        ActionMap acoes = getActionMap();
        entrada.put(KeyStroke.getKeyStroke(tecla, 0), nome);
        acoes.put(nome, new AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(ActionEvent event) {
                acao.run();
            }
        });
    }

    private void mudarDirecao(Cobrinha.Direcao direcao) {
        // Ignora entradas de direção fora de uma partida ativa.
        if (estado == Estado.JOGANDO && cobrinha != null) {
            cobrinha.mudarDirecao(direcao);
        }
    }

    private void pausarOuRetomar() {
        // Alterna entre jogo e pausa sem alterar a posição ou a pontuação.
        if (estado == Estado.JOGANDO) {
            estado = Estado.PAUSADO;
            atualizarEstadoSeletores();
            temporizador.stop();
            repaint();
        } else if (estado == Estado.PAUSADO) {
            estado = Estado.JOGANDO;
            atualizarEstadoSeletores();
            ultimoQuadroNs = System.nanoTime();
            tempoAcumuladoNs = 0;
            temporizador.start();
            repaint();
        }
    }

    private void iniciarOuReiniciar() {
        // Reinicializa os dados somente ao iniciar uma nova partida ou após o fim.
        if (estado == Estado.INICIO || estado == Estado.FIM) {
            cobrinha = new Cobrinha(
                    mapaSelecionado.colunas / 2,
                    mapaSelecionado.linhas / 2);
            cobrinha.definirCor(corSelecionada);
            cobrinha.definirFormato(formatoSelecionado);
            comida = new Comida(0, 0);
            pontuacao = 0;
            venceu = false;
            turboRestanteNs = 0;
            lentoRestanteNs = 0;
            multiplicadorRestanteNs = 0;
            escudoAtivo = false;
            estado = Estado.JOGANDO;
            atualizarEstadoSeletores();
            posicionarComida();
            tempoAcumuladoNs = 0;
            ultimoQuadroNs = System.nanoTime();
            temporizador.start();
            repaint();
        }
    }

    private void atualizarJogo() {
        long agora = System.nanoTime();
        long decorrido = Math.max(0, agora - ultimoQuadroNs);
        ultimoQuadroNs = agora;
        long tempoSimulado = Math.min(decorrido, PASSO_MOVIMENTO_NS);
        turboRestanteNs = Math.max(0, turboRestanteNs - tempoSimulado);
        lentoRestanteNs = Math.max(0, lentoRestanteNs - tempoSimulado);
        multiplicadorRestanteNs = Math.max(0, multiplicadorRestanteNs - tempoSimulado);
        tempoAcumuladoNs += Math.min(decorrido, intervaloMovimentoNs());

        // Converte o tempo acumulado em passos discretos de movimento.
        while (tempoAcumuladoNs >= intervaloMovimentoNs() && estado == Estado.JOGANDO) {
            tempoAcumuladoNs -= intervaloMovimentoNs();
            moverUmaCelula();
        }
        repaint();

        // Para as atualizações periódicas quando a animação inicial já terminou.
        if (estado == Estado.INICIO
                && agora - inicioEntradaNs >= DURACAO_ENTRADA_NS) {
            temporizador.stop();
        }
    }

    private void moverUmaCelula() {
        cobrinha.mover();

        // Aplica primeiro as condições de derrota antes de verificar a comida.
        boolean colidiuNaParede = cobrinha.getX() < 0
                || cobrinha.getX() >= mapaSelecionado.colunas
                || cobrinha.getY() < 0
                || cobrinha.getY() >= mapaSelecionado.linhas;
        boolean colidiuComOCorpo = cobrinha.colidiuComProprioCorpo();
        if (colidiuNaParede || colidiuComOCorpo) {
            if (escudoAtivo) {
                escudoAtivo = false;
                if (colidiuNaParede) {
                    cobrinha.envolverNasBordas(
                            mapaSelecionado.colunas, mapaSelecionado.linhas);
                }
            } else {
                if (colidiuNaParede) {
                    cobrinha.restaurarPosicaoAnterior();
                }
                estado = Estado.FIM;
                atualizarEstadoSeletores();
                temporizador.stop();
                return;
            }
        }

        // Comer aumenta a cobrinha e a pontuação, e reposiciona a comida.
        if (cobrinha.getX() == comida.getX() && cobrinha.getY() == comida.getY()) {
            Comida.TipoFruta frutaConsumida = comida.getTipo();
            long agora = System.nanoTime();
            cobrinha.crescer(
                    frutaConsumida == Comida.TipoFruta.MACA
                            || frutaConsumida == Comida.TipoFruta.ESPECIAL
                            ? 2
                            : 1);
            switch (frutaConsumida) {
                case LARANJA:
                    turboRestanteNs = DURACAO_PODER_NS;
                    lentoRestanteNs = 0;
                    break;
                case LIMAO:
                    escudoAtivo = true;
                    break;
                case UVA:
                    multiplicadorRestanteNs = DURACAO_PODER_NS;
                    break;
                case BANANA:
                    turboRestanteNs = 0;
                    lentoRestanteNs = DURACAO_PODER_NS;
                    break;
                case CEREJA:
                    break;
                case KIWI:
                    cobrinha.encolher(2);
                    break;
                case ESPECIAL:
                    turboRestanteNs = DURACAO_PODER_NS;
                    lentoRestanteNs = 0;
                    escudoAtivo = true;
                    multiplicadorRestanteNs = DURACAO_PODER_NS;
                    break;
                case MACA:
                    break;
                default:
                    throw new IllegalStateException("Tipo de fruta desconhecido.");
            }
            int pontosBase = frutaConsumida == Comida.TipoFruta.CEREJA ? 40 : 10;
            pontuacao += pontosBase * (multiplicadorRestanteNs > 0 ? 2 : 1);
            inicioFeedbackPontuacaoNs = agora;
            posicionarComida();
        }
    }

    private long intervaloMovimentoNs() {
        if (turboRestanteNs > 0) {
            return PASSO_TURBO_NS;
        }
        return lentoRestanteNs > 0 ? PASSO_LENTO_NS : PASSO_MOVIMENTO_NS;
    }

    private String textoStatusPoder() {
        if (estado != Estado.JOGANDO && estado != Estado.PAUSADO) {
            return "SETAS / WASD";
        }

        StringBuilder status = new StringBuilder();
        if (turboRestanteNs > 0) {
            status.append("TURBO ").append(segundosRestantes(turboRestanteNs)).append('s');
        }
        if (lentoRestanteNs > 0) {
            if (status.length() > 0) {
                status.append("  |  ");
            }
            status.append("LENTO ").append(segundosRestantes(lentoRestanteNs)).append('s');
        }
        if (multiplicadorRestanteNs > 0) {
            if (status.length() > 0) {
                status.append("  |  ");
            }
            status.append("2X ").append(segundosRestantes(multiplicadorRestanteNs)).append('s');
        }
        if (escudoAtivo) {
            if (status.length() > 0) {
                status.append("  |  ");
            }
            status.append("ESCUDO");
        }
        return status.length() == 0 ? "SETAS / WASD" : status.toString();
    }

    private static int segundosRestantes(long nanos) {
        return (int) Math.ceil(nanos / 1_000_000_000.0);
    }

    private void posicionarComida() {
        List<java.awt.Point> celulasLivres = new ArrayList<>();
        // Busca as posições disponíveis para evitar que a comida apareça sob a cobrinha.
        for (int y = 0; y < mapaSelecionado.linhas; y++) {
            for (int x = 0; x < mapaSelecionado.colunas; x++) {
                if (!cobrinha.ocupa(x, y)) {
                    celulasLivres.add(new java.awt.Point(x, y));
                }
            }
        }

        // A ausência de células livres significa que a partida foi vencida.
        if (celulasLivres.isEmpty()) {
            venceu = true;
            estado = Estado.FIM;
            atualizarEstadoSeletores();
            temporizador.stop();
            return;
        }

        java.awt.Point posicao = celulasLivres.get(
                ThreadLocalRandom.current().nextInt(celulasLivres.size()));
        comida.reposicionar(posicao.x, posicao.y);
    }

    @Override
    protected void paintComponent(Graphics graficos) {
        super.paintComponent(graficos);
        Graphics2D g2 = (Graphics2D) graficos.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        // Mantém a pintura dividida entre cenário, elementos e sobreposição de estado.
        desenharTabuleiro(g2);
        desenharElementos(g2);
        if (estado != Estado.JOGANDO) {
            desenharMensagem(g2);
        }

        g2.dispose();
    }

    private void desenharTabuleiro(Graphics2D g2) {
        // Renderiza a moldura, cabeçalho, pontuação e grade em camadas.
        GradientPaint fundo = new GradientPaint(
                0, 0, new Color(13, 21, 38),
                0, getHeight(), new Color(7, 12, 24));
        g2.setPaint(fundo);
        g2.fillRect(0, 0, getWidth(), getHeight());

        GradientPaint cabecalho = new GradientPaint(
                0, 0, new Color(20, 31, 52),
                getWidth(), 0, new Color(12, 20, 36));
        g2.setPaint(cabecalho);
        g2.fillRect(0, 0, getWidth(), ALTURA_CABECALHO);

        g2.setColor(new Color(74, 222, 128, 24));
        g2.fillOval(8, 4, 54, 54);
        g2.setColor(DESTAQUE);
        g2.fillRoundRect(18, 14, 34, 34, 11, 11);
        g2.setColor(new Color(11, 18, 32));
        g2.setFont(new Font("SansSerif", Font.BOLD, 19));
        g2.drawString("S", 29, 38);

        g2.setColor(TEXTO);
        g2.setFont(new Font("SansSerif", Font.BOLD, 16));
        g2.drawString("SNAKE", 62, 29);
        g2.setColor(TEXTO_SECUNDARIO);
        String statusPoder = textoStatusPoder();
        g2.setFont(new Font(
                "SansSerif",
                Font.PLAIN,
                statusPoder.equals("SETAS / WASD") ? 11 : 9));
        g2.drawString(statusPoder, 62, 46);

        desenharBotaoSeletor(g2, botaoCor, BOTAO_COR, "COBRA", corSelecionada);
        desenharBotaoSeletor(
                g2, botaoAmbiente, BOTAO_AMBIENTE, ambiente.rotulo, ambiente.corDestaque);
        g2.setColor(TEXTO_SECUNDARIO);
        g2.setFont(new Font("SansSerif", Font.PLAIN, 7));
        g2.drawString(
                mapaSelecionado.colunas + " x " + mapaSelecionado.linhas,
                BOTAO_AMBIENTE.x + 27,
                BOTAO_AMBIENTE.y + 32);
        desenharBotaoFormato(g2);

        int larguraCartao = 138;
        int xCartao = getWidth() - larguraCartao - 16;
        g2.setPaint(new GradientPaint(
                xCartao, 9, new Color(30, 47, 70),
                xCartao, 55, new Color(18, 30, 49)));
        g2.fillRoundRect(xCartao, 9, larguraCartao, 46, 12, 12);
        g2.setColor(new Color(48, 66, 91));
        g2.drawRoundRect(xCartao, 9, larguraCartao, 46, 12, 12);
        g2.setColor(TEXTO_SECUNDARIO);
        g2.setFont(new Font("SansSerif", Font.BOLD, 9));
        g2.drawString("PONTUA\u00c7\u00c3O", xCartao + 12, 25);
        long tempoFeedback = inicioFeedbackPontuacaoNs == 0
                ? DURACAO_FEEDBACK_NS
                : System.nanoTime() - inicioFeedbackPontuacaoNs;
        // Dá destaque temporário à pontuação recém-atualizada.
        if (tempoFeedback < DURACAO_FEEDBACK_NS) {
            float progresso = (float) tempoFeedback / DURACAO_FEEDBACK_NS;
            float escala = 1.0f + (1.0f - progresso) * 0.22f;
            g2.setFont(new Font("SansSerif", Font.BOLD, Math.round(17 * escala)));
            g2.setColor(DESTAQUE);
            g2.drawString(String.format("%03d", pontuacao), xCartao + 12, 46);
        } else {
            g2.setColor(DESTAQUE);
            g2.setFont(new Font("SansSerif", Font.BOLD, 17));
            g2.drawString(String.format("%03d", pontuacao), xCartao + 12, 46);
        }
        g2.setColor(estado == Estado.JOGANDO
                ? new Color(74, 222, 128, 36)
                : new Color(148, 163, 184, 28));
        g2.fillOval(xCartao + larguraCartao - 29, 15, 18, 18);
        g2.setColor(estado == Estado.JOGANDO ? DESTAQUE : TEXTO_SECUNDARIO);
        g2.fillOval(xCartao + larguraCartao - 24, 20, 8, 8);

        int largura = larguraTabuleiro();
        int altura = alturaTabuleiro();
        g2.translate(margemHorizontalTabuleiro(), 0);
        Color celulaAlternada = ajustarContraste(corFundoTabuleiro, 0.025f);
        Color corGrade = ajustarContraste(corFundoTabuleiro, 0.05f);
        Color corGradePrincipal = ajustarContraste(corFundoTabuleiro, 0.10f);
        GradientPaint tabuleiroGradiente = new GradientPaint(
                0, ALTURA_CABECALHO, ajustarContraste(corFundoTabuleiro, 0.035f),
                0, ALTURA_CABECALHO + altura, ajustarContraste(corFundoTabuleiro, 0.16f));
        g2.setPaint(tabuleiroGradiente);
        g2.fillRect(0, ALTURA_CABECALHO, largura, altura);

        desenharPaisagemAmbiente(g2, largura, altura);
        desenharTexturaAmbiente(g2);

        g2.setPaint(new RadialGradientPaint(
                new Point2D.Float(largura / 2f, ALTURA_CABECALHO + altura / 2f),
                largura * 0.78f,
                new float[] {0f, 1f},
                new Color[] {
                    new Color(
                            ambiente.corDestaque.getRed(),
                            ambiente.corDestaque.getGreen(),
                            ambiente.corDestaque.getBlue(),
                            22),
                    new Color(
                            ambiente.corDestaque.getRed(),
                            ambiente.corDestaque.getGreen(),
                            ambiente.corDestaque.getBlue(),
                            0)
                }));
        g2.fillRect(0, ALTURA_CABECALHO, largura, altura);

        g2.setColor(celulaAlternada);
        // Separa visualmente as células sem competir com os elementos do jogo.
        for (int y = 0; y < mapaSelecionado.linhas; y++) {
            for (int x = 0; x < mapaSelecionado.colunas; x++) {
                if ((x + y) % 2 == 0) {
                    g2.fillRect(
                            x * tamanhoCelula() + 1,
                            ALTURA_CABECALHO + y * tamanhoCelula() + 1,
                            tamanhoCelula() - 1,
                            tamanhoCelula() - 1);
                }
            }
        }

        g2.setColor(new Color(255, 255, 255, 8));
        // Aplica uma textura discreta e determinística ao tabuleiro.
        for (int y = 0; y < mapaSelecionado.linhas; y++) {
            for (int x = 0; x < mapaSelecionado.colunas; x++) {
                if ((x * 7 + y * 13) % 19 == 0) {
                    g2.fillRect(
                            x * tamanhoCelula() + 9,
                            ALTURA_CABECALHO + y * tamanhoCelula() + 9,
                            2,
                            2);
                }
            }
        }

        // Desenha a grade com linhas principais a cada cinco células.
        for (int x = 0; x <= mapaSelecionado.colunas; x++) {
            if (x % 5 == 0) {
                g2.setColor(corGradePrincipal);
            } else {
                g2.setColor(corGrade);
            }
            int posicaoX = x * tamanhoCelula();
            g2.drawLine(posicaoX, ALTURA_CABECALHO, posicaoX, ALTURA_CABECALHO + altura);
        }
        for (int y = 0; y <= mapaSelecionado.linhas; y++) {
            if (y % 5 == 0) {
                g2.setColor(corGradePrincipal);
            } else {
                g2.setColor(corGrade);
            }
            int posicaoY = ALTURA_CABECALHO + y * tamanhoCelula();
            g2.drawLine(0, posicaoY, largura, posicaoY);
        }

        g2.setColor(new Color(46, 62, 87));
        g2.drawRect(0, ALTURA_CABECALHO, largura - 1, altura - 1);

        g2.setColor(new Color(
                ambiente.corDestaque.getRed(),
                ambiente.corDestaque.getGreen(),
                ambiente.corDestaque.getBlue(),
                24));
        g2.setStroke(new BasicStroke(2f));
        g2.drawRect(3, ALTURA_CABECALHO + 3, largura - 7, altura - 7);
        g2.translate(-margemHorizontalTabuleiro(), 0);
    }

    private void desenharBotaoSeletor(
            Graphics2D g2, JButton botao, Rectangle limites, String rotulo, Color corAmostra) {
        desenharFundoBotaoSeletor(g2, botao, limites);
        g2.setColor(botao.isEnabled() ? corAmostra : new Color(
                corAmostra.getRed(), corAmostra.getGreen(), corAmostra.getBlue(), 110));
        g2.fillRoundRect(limites.x + 7, limites.y + 9, 16, 18, 5, 5);
        Color contorno = ajustarContraste(corAmostra, 0.65f);
        g2.setColor(botao.isEnabled() ? contorno : new Color(
                contorno.getRed(), contorno.getGreen(), contorno.getBlue(), 110));
        g2.drawRoundRect(limites.x + 7, limites.y + 9, 16, 18, 5, 5);
        desenharRotuloBotao(g2, botao, limites, rotulo);
    }

    private void desenharBotaoFormato(Graphics2D g2) {
        desenharFundoBotaoSeletor(g2, botaoFormato, BOTAO_FORMATO);
        int x = BOTAO_FORMATO.x + 7;
        int y = BOTAO_FORMATO.y + 9;
        Shape forma = criarFormaFormato(formatoSelecionado, x, y, 16, 18);
        g2.setColor(botaoFormato.isEnabled() ? corSelecionada : new Color(
                corSelecionada.getRed(), corSelecionada.getGreen(),
                corSelecionada.getBlue(), 110));
        g2.fill(forma);
        Color contorno = ajustarContraste(corSelecionada, 0.65f);
        g2.setColor(botaoFormato.isEnabled() ? contorno : new Color(
                contorno.getRed(), contorno.getGreen(), contorno.getBlue(), 110));
        g2.draw(forma);
        desenharRotuloBotao(g2, botaoFormato, BOTAO_FORMATO, formatoSelecionado.getRotulo());
    }

    private void desenharFundoBotaoSeletor(
            Graphics2D g2, JButton botao, Rectangle limites) {
        boolean habilitado = botao.isEnabled();
        boolean selecionado = habilitado
                && (botao.getModel().isRollover() || botao.hasFocus());
        g2.setColor(!habilitado
                ? new Color(24, 33, 48)
                : selecionado ? new Color(48, 70, 94) : new Color(29, 43, 63));
        g2.fillRoundRect(limites.x, limites.y, limites.width, limites.height, 12, 12);
        g2.setColor(!habilitado
                ? new Color(38, 49, 66)
                : selecionado ? new Color(96, 122, 150) : new Color(48, 66, 91));
        g2.drawRoundRect(limites.x, limites.y, limites.width, limites.height, 12, 12);
    }

    private void desenharRotuloBotao(
            Graphics2D g2, JButton botao, Rectangle limites, String rotulo) {
        g2.setColor(botao.isEnabled() ? TEXTO : TEXTO_SECUNDARIO);
        g2.setFont(new Font("SansSerif", Font.BOLD, 8));
        g2.drawString(rotulo, limites.x + 27, limites.y + 22);
    }

    private static Shape criarFormaFormato(
            Cobrinha.Formato formato, int x, int y, int largura, int altura) {
        switch (formato) {
            case QUADRADO:
                return new Rectangle2D.Float(x, y, largura, altura);
            case ARREDONDADO:
                return new RoundRectangle2D.Float(x, y, largura, altura, 8, 8);
            case REDONDO:
                return new Ellipse2D.Float(x, y, largura, altura);
            case DIAMANTE:
                return new Polygon(
                        new int[] {x + largura / 2, x + largura, x + largura / 2, x},
                        new int[] {y, y + altura / 2, y + altura, y + altura / 2},
                        4);
            default:
                throw new IllegalStateException("Formato desconhecido.");
        }
    }

    private void desenharPaisagemAmbiente(Graphics2D g2, int largura, int altura) {
        Graphics2D paisagem = (Graphics2D) g2.create();
        paisagem.clipRect(0, ALTURA_CABECALHO, largura, altura);
        int base = ALTURA_CABECALHO;
        switch (ambiente) {
            case ILHA:
                paisagem.setColor(new Color(45, 212, 191, 24));
                for (int y = base + 30; y < base + altura; y += 84) {
                    for (int x = -35; x < largura; x += 112) {
                        paisagem.drawArc(x, y, 72, 26, 0, 180);
                        paisagem.drawArc(x + 36, y + 22, 72, 26, 0, 180);
                    }
                }
                paisagem.setColor(new Color(250, 204, 21, 28));
                paisagem.fillOval(largura - 148, base + 78, 118, 52);
                paisagem.fillOval(28, base + altura - 112, 132, 58);
                paisagem.setColor(new Color(255, 242, 190, 36));
                paisagem.drawOval(largura - 148, base + 78, 118, 52);
                paisagem.drawOval(28, base + altura - 112, 132, 58);
                break;
            case VULCAO:
                paisagem.setColor(new Color(22, 18, 26, 72));
                paisagem.fillPolygon(new Polygon(
                        new int[] {largura / 5, largura / 2, largura * 4 / 5},
                        new int[] {base + altura * 3 / 4, base + altura / 5,
                            base + altura * 3 / 4},
                        3));
                paisagem.setColor(new Color(239, 68, 68, 52));
                paisagem.drawLine(
                        largura / 2, base + altura / 3,
                        largura / 2 - 22, base + altura / 2);
                paisagem.drawLine(
                        largura / 2 - 22, base + altura / 2,
                        largura / 2 + 11, base + altura * 3 / 5);
                paisagem.drawLine(
                        largura / 2 + 11, base + altura * 3 / 5,
                        largura / 2 - 5, base + altura * 3 / 4);
                paisagem.setColor(new Color(251, 146, 60, 60));
                paisagem.drawLine(
                        largura / 2 + 8, base + altura / 2,
                        largura / 2 + 37, base + altura * 2 / 3);
                paisagem.drawLine(
                        largura / 2 + 37, base + altura * 2 / 3,
                        largura / 2 + 30, base + altura * 3 / 4);
                break;
            case FLORESTA:
                for (int y = base + 38; y < base + altura; y += 152) {
                    desenharArvore(paisagem, -8, y);
                    desenharArvore(paisagem, largura - 58, y + 66);
                }
                paisagem.setColor(new Color(163, 230, 53, 26));
                for (int x = 26; x < largura; x += 88) {
                    paisagem.drawArc(x, base + altura - 44, 34, 24, 0, 180);
                }
                break;
            case NEVE:
                paisagem.setColor(new Color(30, 64, 92, 56));
                paisagem.fillPolygon(new Polygon(
                        new int[] {0, largura / 4, largura / 2, largura * 3 / 4, largura},
                        new int[] {base + altura * 3 / 4, base + altura / 3,
                            base + altura * 3 / 4, base + altura / 4,
                            base + altura * 3 / 4},
                        5));
                paisagem.setColor(new Color(224, 242, 254, 78));
                paisagem.drawLine(
                        largura / 4, base + altura / 3,
                        largura / 3, base + altura / 2);
                paisagem.drawLine(
                        largura / 3, base + altura / 2,
                        largura / 2, base + altura * 3 / 4);
                paisagem.drawLine(
                        largura * 3 / 4, base + altura / 4,
                        largura * 5 / 6, base + altura / 2);
                paisagem.drawLine(
                        largura * 5 / 6, base + altura / 2,
                        largura, base + altura * 3 / 4);
                paisagem.setColor(new Color(224, 242, 254, 38));
                for (int y = base + 46; y < base + altura; y += 116) {
                    for (int x = 35; x < largura; x += 104) {
                        paisagem.fillOval(x, y, 3, 3);
                    }
                }
                break;
            default:
                throw new IllegalStateException("Ambiente desconhecido.");
        }
        paisagem.dispose();
    }

    private void desenharArvore(Graphics2D g2, int x, int y) {
        g2.setColor(new Color(107, 78, 55, 42));
        g2.fillRoundRect(x + 23, y + 24, 10, 34, 5, 5);
        g2.setColor(new Color(34, 139, 94, 38));
        g2.fillOval(x, y + 8, 48, 34);
        g2.fillOval(x + 12, y - 4, 42, 34);
        g2.fillOval(x + 24, y + 10, 42, 34);
        g2.setColor(new Color(163, 230, 53, 28));
        g2.drawArc(x + 8, y + 16, 34, 20, 20, 125);
    }

    private void desenharTexturaAmbiente(Graphics2D g2) {
        Color detalhe = new Color(
                ambiente.corDestaque.getRed(),
                ambiente.corDestaque.getGreen(),
                ambiente.corDestaque.getBlue(),
                68);
        Color detalheSecundario = new Color(
                ambiente.corTextura.getRed(),
                ambiente.corTextura.getGreen(),
                ambiente.corTextura.getBlue(),
                76);
        g2.setColor(detalhe);
        for (int y = 0; y < mapaSelecionado.linhas; y++) {
            for (int x = 0; x < mapaSelecionado.colunas; x++) {
                if ((x * 3 + y * 7) % 7 != 0) {
                    continue;
                }

                int px = x * tamanhoCelula() + 5;
                int py = ALTURA_CABECALHO + y * tamanhoCelula() + 5;
                switch (ambiente) {
                    case ILHA:
                        g2.drawArc(px - 2, py + 1, 12, 8, 0, 180);
                        g2.drawArc(px + 3, py + 5, 11, 6, 0, 180);
                        if ((x + y) % 3 == 0) {
                            g2.setColor(detalheSecundario);
                            g2.fillOval(px + 10, py + 2, 3, 3);
                            g2.setColor(detalhe);
                        }
                        break;
                    case VULCAO:
                        g2.setColor(detalheSecundario);
                        g2.fillOval(px + 2, py + 2, 5, 5);
                        g2.setColor(detalhe);
                        g2.drawLine(px, py, px + 4, py + 5);
                        g2.drawLine(px + 4, py + 5, px + 7, py + 2);
                        g2.drawLine(px + 7, py + 2, px + 11, py + 8);
                        break;
                    case FLORESTA:
                        g2.fillOval(px + 1, py, 5, 9);
                        g2.fillOval(px + 5, py + 3, 5, 8);
                        g2.setColor(detalheSecundario);
                        g2.drawLine(px + 3, py + 2, px + 7, py + 8);
                        g2.drawLine(px + 7, py + 5, px + 10, py + 10);
                        g2.setColor(detalhe);
                        break;
                    case NEVE:
                        g2.drawLine(px + 5, py, px + 5, py + 10);
                        g2.drawLine(px, py + 5, px + 10, py + 5);
                        g2.drawLine(px + 1, py + 1, px + 9, py + 9);
                        g2.drawLine(px + 9, py + 1, px + 1, py + 9);
                        g2.setColor(detalheSecundario);
                        g2.fillOval(px + 4, py + 4, 3, 3);
                        g2.setColor(detalhe);
                        break;
                    default:
                        throw new IllegalStateException("Ambiente desconhecido.");
                }
            }
        }
    }

    private static Color brighter(Color cor) {
        return cor.brighter().brighter();
    }

    private static Color ajustarContraste(Color cor, float intensidade) {
        float brilho = cor.getRed() * 0.2126f
                + cor.getGreen() * 0.7152f
                + cor.getBlue() * 0.0722f;
        int alvo = brilho < 128 ? 255 : 0;
        return new Color(
                Math.round(cor.getRed() + (alvo - cor.getRed()) * intensidade),
                Math.round(cor.getGreen() + (alvo - cor.getGreen()) * intensidade),
                Math.round(cor.getBlue() + (alvo - cor.getBlue()) * intensidade));
    }

    private void desenharElementos(Graphics2D g2) {
        if (cobrinha == null) {
            return;
        }

        elementos.clear();
        elementos.add(cobrinha);
        elementos.add(comida);

        Graphics2D tabuleiro = (Graphics2D) g2.create();
        tabuleiro.translate(margemHorizontalTabuleiro(), ALTURA_CABECALHO);
        double progresso = estado == Estado.JOGANDO
                ? (double) tempoAcumuladoNs / intervaloMovimentoNs()
                : 1.0;
        // Usa polimorfismo para desenhar a cobrinha e a comida no espaço do tabuleiro.
        for (ElementoJogo elemento : elementos) {
            elemento.desenhar(tabuleiro, tamanhoCelula(), progresso);
        }
        tabuleiro.dispose();
    }

    private void desenharMensagem(Graphics2D g2) {
        // Sobrepõe o tabuleiro com um cartão de início, pausa, vitória ou derrota.
        int largura = larguraTabuleiro();
        int altura = alturaTabuleiro();
        int margem = margemHorizontalTabuleiro();
        g2.setComposite(AlphaComposite.SrcOver.derive(0.68f));
        g2.setColor(FUNDO);
        g2.fill(new Rectangle2D.Double(margem, ALTURA_CABECALHO, largura, altura));
        g2.setComposite(AlphaComposite.SrcOver);

        int cartaoLargura = Math.min(450, largura - 20);
        int cartaoAltura = 208;
        int cartaoX = margem + (largura - cartaoLargura) / 2;
        int cartaoY = ALTURA_CABECALHO + (altura - cartaoAltura) / 2;

        // Suaviza a entrada do cartão sem animar os outros estados.
        if (estado == Estado.INICIO) {
            long tempoEntrada = Math.max(
                    0L,
                    System.nanoTime() - inicioEntradaNs);
            float progressoEntrada = (float) Math.min(
                    1.0,
                    (double) tempoEntrada / DURACAO_ENTRADA_NS);
            float suavizado = progressoEntrada * progressoEntrada
                    * (3.0f - 2.0f * progressoEntrada);
            g2.setComposite(AlphaComposite.SrcOver.derive(
                    0.15f + 0.85f * suavizado));
        }

        g2.setColor(new Color(0, 0, 0, 100));
        g2.fillRoundRect(cartaoX, cartaoY + 7, cartaoLargura, cartaoAltura, 24, 24);
        g2.setPaint(new GradientPaint(
                cartaoX, cartaoY, new Color(28, 44, 66),
                cartaoX, cartaoY + cartaoAltura, CARTAO));
        g2.fillRoundRect(cartaoX, cartaoY, cartaoLargura, cartaoAltura, 24, 24);
        g2.setColor(new Color(48, 66, 91));
        g2.drawRoundRect(cartaoX, cartaoY, cartaoLargura, cartaoAltura, 24, 24);
        g2.setComposite(AlphaComposite.SrcOver);

        String titulo;
        String etiqueta;
        String detalhe;
        String instrucao;
        String dica;
        // Seleciona o conteúdo do cartão a partir do estado atual da partida.
        if (estado == Estado.INICIO) {
            titulo = "Jogo da Cobrinha";
            etiqueta = "ARCADE CL\u00c1SSICO";
            detalhe = "Pegue a comida e evite as colis\u00f5es.";
            instrucao = "CLIQUE, ESPA\u00c7O OU ENTER";
            dica = "Use as setas ou W A S D para se mover";
        } else if (estado == Estado.PAUSADO) {
            titulo = "Jogo pausado";
            etiqueta = "PARTIDA EM PAUSA";
            detalhe = "Pontua\u00e7\u00e3o atual: " + pontuacao;
            instrucao = "PRESSIONE P PARA CONTINUAR";
            dica = "Use as setas ou W A S D para se mover";
        } else if (venceu) {
            titulo = "Voc\u00ea venceu!";
            etiqueta = "TABULEIRO COMPLETO";
            detalhe = "Pontua\u00e7\u00e3o final: " + pontuacao;
            instrucao = "CLIQUE, ESPA\u00c7O OU ENTER";
            dica = "Incr\u00edvel! Voc\u00ea ocupou todo o tabuleiro.";
        } else {
            titulo = "Fim de jogo";
            etiqueta = "PARTIDA ENCERRADA";
            detalhe = "Pontua\u00e7\u00e3o final: " + pontuacao;
            instrucao = "CLIQUE, ESPA\u00c7O OU ENTER";
            dica = "Tente outra vez e supere sua pontua\u00e7\u00e3o.";
        }

        g2.setColor(new Color(74, 222, 128, 18));
        g2.fillRoundRect((getWidth() - 166) / 2, cartaoY + 22, 166, 24, 12, 12);
        desenharTextoCentralizado(g2, etiqueta, cartaoY + 39, 11, Font.BOLD, DESTAQUE);
        desenharTextoCentralizado(g2, titulo, cartaoY + 79, 27, Font.BOLD, TEXTO);
        desenharTextoCentralizado(g2, detalhe, cartaoY + 106, 14, Font.PLAIN, TEXTO_SECUNDARIO);

        int botaoLargura = Math.min(322, cartaoLargura - 40);
        int botaoX = margem + (largura - botaoLargura) / 2;
        int botaoY = cartaoY + 124;
        botaoIniciar = new Rectangle(botaoX, botaoY, botaoLargura, 37);
        botaoAcao.setBounds(botaoIniciar);
        botaoAcao.setVisible(estado != Estado.JOGANDO && estado != Estado.PAUSADO);
        botaoAcao.setText("");
        boolean sobreBotaoAcao = botaoAcao.getModel().isRollover() || botaoAcao.hasFocus();
        g2.setColor(new Color(74, 222, 128, sobreBotaoAcao ? 30 : 16));
        g2.fillRoundRect(botaoX - 3, botaoY - 3, botaoLargura + 6, 43, 15, 15);
        g2.setPaint(new GradientPaint(
                botaoX, botaoY,
                sobreBotaoAcao ? new Color(48, 112, 82) : new Color(42, 91, 67),
                botaoX, botaoY + 37,
                sobreBotaoAcao ? new Color(36, 75, 58) : new Color(28, 60, 48)));
        g2.fillRoundRect(botaoX, botaoY, botaoLargura, 37, 12, 12);
        g2.setColor(sobreBotaoAcao
                ? new Color(108, 190, 146)
                : new Color(74, 140, 106));
        g2.drawRoundRect(botaoX, botaoY, botaoLargura, 37, 12, 12);
        desenharTextoCentralizado(g2, instrucao, botaoY + 24, 11, Font.BOLD, DESTAQUE);
        desenharTextoCentralizado(g2, dica, cartaoY + 186, 12, Font.PLAIN, TEXTO_SECUNDARIO);
    }

    private void desenharTextoCentralizado(
            Graphics2D g2, String texto, int y, int tamanho, int estilo, Color cor) {
        g2.setFont(new Font("SansSerif", estilo, tamanho));
        g2.setColor(cor);
        FontMetrics metricas = g2.getFontMetrics();
        int x = margemHorizontalTabuleiro()
                + (larguraTabuleiro() - metricas.stringWidth(texto)) / 2;
        g2.drawString(texto, x, y);
    }

    /** Estados que determinam os controles e a apresentação da partida. */
    private enum Estado {
        INICIO,
        JOGANDO,
        PAUSADO,
        FIM
    }

    private enum Mapa {
        PEQUENO("🔹", "Pequeno", 20, 20, 20),
        MEDIO("🔷", "Médio", 30, 30, 20),
        GRANDE("🔶", "Grande", 40, 40, 16);

        private final String emoji;
        private final String nome;
        private final int colunas;
        private final int linhas;
        private final int tamanhoCelula;
        private final String rotulo;

        Mapa(String emoji, String nome, int colunas, int linhas, int tamanhoCelula) {
            this.emoji = emoji;
            this.nome = nome;
            this.colunas = colunas;
            this.linhas = linhas;
            this.tamanhoCelula = tamanhoCelula;
            this.rotulo = nome + " (" + colunas + " x " + linhas + ")";
        }
    }

    private enum Ambiente {
        ILHA(
                "🏝️", "Ilha", "ILHA",
                new Color(20, 83, 89), new Color(45, 212, 191), new Color(250, 204, 21)),
        VULCAO(
                "🌋", "Vulcão", "VULCÃO",
                new Color(54, 35, 39), new Color(251, 146, 60), new Color(239, 68, 68)),
        FLORESTA(
                "🌲", "Floresta", "FLORESTA",
                new Color(27, 75, 55), new Color(74, 222, 128), new Color(163, 230, 53)),
        NEVE(
                "❄️", "Neve", "NEVE",
                new Color(52, 88, 121), new Color(125, 211, 252), new Color(224, 242, 254));
        private final String emoji;
        private final String nome;
        private final String rotulo;
        private final Color corFundo;
        private final Color corDestaque;
        private final Color corTextura;

        Ambiente(
                String emoji,
                String nome,
                String rotulo,
                Color corFundo,
                Color corDestaque,
                Color corTextura) {
            this.emoji = emoji;
            this.nome = nome;
            this.rotulo = rotulo;
            this.corFundo = corFundo;
            this.corDestaque = corDestaque;
            this.corTextura = corTextura;
        }
    }

    private static class AmostraMapa implements Icon {
        private final Mapa mapa;

        AmostraMapa(Mapa mapa) {
            this.mapa = mapa;
        }

        @Override
        public int getIconWidth() {
            return 18;
        }

        @Override
        public int getIconHeight() {
            return 16;
        }

        @Override
        public void paintIcon(Component componente, Graphics graficos, int x, int y) {
            Graphics2D g2 = (Graphics2D) graficos.create();
            int divisao = mapa == Mapa.PEQUENO ? 2 : mapa == Mapa.MEDIO ? 3 : 4;
            int tamanho = divisao == 4 ? 3 : 4;
            int espacamento = 1;
            Color cor = mapa == Mapa.PEQUENO
                    ? new Color(74, 222, 128)
                    : mapa == Mapa.MEDIO ? new Color(56, 189, 248) : new Color(251, 146, 60);
            for (int linha = 0; linha < divisao; linha++) {
                for (int coluna = 0; coluna < divisao; coluna++) {
                    int px = x + 1 + coluna * (tamanho + espacamento);
                    int py = y + 1 + linha * (tamanho + espacamento);
                    g2.setColor(cor);
                    g2.fillRoundRect(px, py, tamanho, tamanho, 2, 2);
                }
            }
            g2.dispose();
        }
    }

    private static class AmostraFormato implements Icon {
        private final Cobrinha.Formato formato;
        private final Color cor;

        AmostraFormato(Cobrinha.Formato formato, Color cor) {
            this.formato = formato;
            this.cor = cor;
        }

        @Override
        public int getIconWidth() {
            return 42;
        }

        @Override
        public int getIconHeight() {
            return 18;
        }

        @Override
        public void paintIcon(Component componente, Graphics graficos, int x, int y) {
            Graphics2D g2 = (Graphics2D) graficos.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            for (int i = 0; i < 3; i++) {
                Shape forma = criarFormaFormato(formato, x + i * 12, y + 3, 10, 12);
                g2.setColor(new Color(5, 10, 20, 70));
                Shape sombra = criarFormaFormato(formato, x + i * 12 + 1, y + 4, 10, 12);
                g2.fill(sombra);
                g2.setColor(i == 2 ? cor.brighter() : cor);
                g2.fill(forma);
                g2.setColor(new Color(255, 255, 255, 75));
                g2.draw(forma);
            }
            g2.dispose();
        }
    }

    private static class AmostraCor implements Icon {
        private final Color cor;

        AmostraCor(Color cor) {
            this.cor = cor;
        }

        @Override
        public int getIconWidth() {
            return 18;
        }

        @Override
        public int getIconHeight() {
            return 16;
        }

        @Override
        public void paintIcon(Component componente, Graphics graficos, int x, int y) {
            Graphics2D g2 = (Graphics2D) graficos.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(cor);
            g2.fillRoundRect(x + 1, y + 1, 15, 13, 5, 5);
            g2.setColor(ajustarContraste(cor, 0.65f));
            g2.drawRoundRect(x + 1, y + 1, 15, 13, 5, 5);
            g2.dispose();
        }
    }
}
