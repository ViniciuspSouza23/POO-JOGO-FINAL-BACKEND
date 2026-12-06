package br.com.jogopoo;

import java.awt.Color;
import java.awt.BasicStroke;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Especializa {@link ElementoJogo} para representar a comida coletável.
 *
 * <p>Herda e encapsula sua posição na classe base e implementa seu próprio desenho.</p>
 */
public class Comida extends ElementoJogo {
    private static final int CHANCE_FRUTA_ESPECIAL = 10;
    private static final TipoFruta[] FRUTAS_COMUNS = {
        TipoFruta.MACA,
        TipoFruta.LARANJA,
        TipoFruta.LIMAO,
        TipoFruta.UVA,
        TipoFruta.BANANA,
        TipoFruta.CEREJA,
        TipoFruta.KIWI
    };

    private TipoFruta tipo = TipoFruta.MACA;

    public Comida(int x, int y) {
        super(x, y);
    }

    void reposicionar(int x, int y) {
        definirPosicao(x, y);
        ThreadLocalRandom aleatorio = ThreadLocalRandom.current();
        tipo = aleatorio.nextInt(100) < CHANCE_FRUTA_ESPECIAL
                ? TipoFruta.ESPECIAL
                : FRUTAS_COMUNS[aleatorio.nextInt(FRUTAS_COMUNS.length)];
    }

    public TipoFruta getTipo() {
        return tipo;
    }

    @Override
    public void desenhar(Graphics2D graficos, int tamanhoCelula, double progresso) {
        Graphics2D fruta = (Graphics2D) graficos.create();
        fruta.translate(getX() * tamanhoCelula, getY() * tamanhoCelula);
        double escala = tamanhoCelula / 24.0;
        fruta.scale(escala, escala);
        fruta.setRenderingHint(
                RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        fruta.setRenderingHint(
                RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        desenharAura(fruta);
        fruta.setColor(new Color(3, 8, 18, 75));
        fruta.fill(new Ellipse2D.Double(5, 19, 14, 2.5));

        switch (tipo) {
            case MACA:
                desenharMaca(fruta);
                break;
            case LARANJA:
                desenharLaranja(fruta);
                break;
            case LIMAO:
                desenharLimao(fruta);
                break;
            case UVA:
                desenharUvas(fruta);
                break;
            case BANANA:
                desenharBanana(fruta);
                break;
            case CEREJA:
                desenharCerejas(fruta);
                break;
            case KIWI:
                desenharKiwi(fruta);
                break;
            case ESPECIAL:
                desenharFrutaEspecial(fruta);
                break;
            default:
                throw new IllegalStateException("Tipo de fruta desconhecido.");
        }
        fruta.dispose();
    }

    private void desenharAura(Graphics2D graficos) {
        Color auraTransparente = new Color(
                tipo.aura.getRed(), tipo.aura.getGreen(), tipo.aura.getBlue(), 0);
        graficos.setPaint(new RadialGradientPaint(
                new Point2D.Double(12, 12),
                13,
                new float[] {0f, 1f},
                new Color[] {tipo.aura, auraTransparente}));
        graficos.fill(new Ellipse2D.Double(0, 0, 24, 24));
    }

    private void desenharMaca(Graphics2D graficos) {
        Path2D.Double forma = new Path2D.Double();
        forma.moveTo(12, 7);
        forma.curveTo(8, 3, 3, 6, 4, 12);
        forma.curveTo(4, 17, 7, 20, 11, 20);
        forma.curveTo(12, 20, 12, 19, 13, 20);
        forma.curveTo(18, 21, 21, 16, 20, 11);
        forma.curveTo(20, 6, 16, 4, 12, 7);
        preencherFruta(graficos, forma, 4, 5, 20, 20);
        Path2D.Double cabinho = new Path2D.Double();
        cabinho.moveTo(12, 7);
        cabinho.curveTo(12, 5, 13, 4, 14, 3);
        graficos.setColor(new Color(91, 52, 28));
        graficos.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        graficos.draw(cabinho);
        desenharFolha(graficos, 13, 5, 18, 3, 17, 7);
        desenharBrilho(graficos, 7, 9, 2, 5);
    }

    private void desenharLaranja(Graphics2D graficos) {
        Shape forma = new Ellipse2D.Double(4, 5, 16, 16);
        preencherFruta(graficos, forma, 4, 5, 20, 21);
        graficos.setColor(new Color(255, 242, 201, 140));
        graficos.setStroke(new BasicStroke(0.7f));
        graficos.drawArc(7, 8, 10, 10, 15, 110);
        graficos.drawArc(7, 8, 10, 10, 195, 110);
        desenharFolha(graficos, 12, 6, 17, 3, 16, 7);
        graficos.setColor(new Color(255, 247, 214, 175));
        graficos.fill(new Ellipse2D.Double(7, 8, 2, 3));
    }

    private void desenharLimao(Graphics2D graficos) {
        Path2D.Double forma = new Path2D.Double();
        forma.moveTo(3, 13);
        forma.curveTo(7, 6, 16, 5, 21, 11);
        forma.curveTo(18, 18, 9, 20, 3, 13);
        forma.closePath();
        preencherFruta(graficos, forma, 3, 6, 21, 19);
        graficos.setColor(new Color(255, 255, 219, 145));
        graficos.setStroke(new BasicStroke(0.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        graficos.drawArc(7, 9, 10, 6, 185, 140);
        desenharFolha(graficos, 14, 8, 19, 5, 17, 9);
    }

    private void desenharUvas(Graphics2D graficos) {
        graficos.setColor(new Color(83, 55, 37));
        graficos.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        graficos.drawLine(12, 5, 12, 9);
        desenharFolha(graficos, 12, 5, 18, 3, 16, 8);
        double[][] bagas = {
            {8, 7}, {12, 7}, {5, 11}, {10, 11}, {15, 11}, {7.5, 15}, {12.5, 15}
        };
        for (double[] baga : bagas) {
            Ellipse2D.Double forma = new Ellipse2D.Double(baga[0], baga[1], 6, 6);
            graficos.setPaint(new GradientPaint(
                    (float) baga[0], (float) baga[1], tipo.corClara,
                    (float) baga[0] + 6, (float) baga[1] + 6, tipo.corEscura));
            graficos.fill(forma);
            graficos.setColor(colorComAlpha(tipo.corEscura, 180));
            graficos.setStroke(new BasicStroke(0.55f));
            graficos.draw(forma);
            graficos.setColor(new Color(255, 255, 255, 155));
            graficos.fill(new Ellipse2D.Double(baga[0] + 1.3, baga[1] + 1, 1.5, 1.5));
        }
    }

    private void desenharBanana(Graphics2D graficos) {
        Path2D.Double forma = new Path2D.Double();
        forma.moveTo(4, 5);
        forma.curveTo(5, 11, 11, 17, 19, 17);
        forma.curveTo(21, 17, 22, 15, 21, 13);
        forma.curveTo(15, 14, 10, 9, 8, 4);
        forma.curveTo(7, 3, 5, 3, 4, 5);
        preencherFruta(graficos, forma, 4, 4, 21, 18);
        graficos.setColor(new Color(255, 255, 221, 175));
        graficos.setStroke(new BasicStroke(1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Path2D.Double reflexo = new Path2D.Double();
        reflexo.moveTo(7, 7);
        reflexo.curveTo(10, 12, 14, 14, 18, 14);
        graficos.draw(reflexo);
        graficos.setColor(new Color(111, 63, 24));
        graficos.fill(new Ellipse2D.Double(3, 4, 2.5, 2.5));
        graficos.fill(new Ellipse2D.Double(19, 15, 2.5, 2.5));
    }

    private void desenharCerejas(Graphics2D graficos) {
        graficos.setColor(new Color(73, 132, 66));
        graficos.setStroke(new BasicStroke(1.25f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Path2D.Double galhos = new Path2D.Double();
        galhos.moveTo(12, 5);
        galhos.curveTo(10, 8, 8, 9, 7, 12);
        galhos.moveTo(12, 5);
        galhos.curveTo(14, 8, 16, 9, 17, 12);
        graficos.draw(galhos);
        desenharCereja(graficos, 3.5, 11);
        desenharCereja(graficos, 13.5, 11);
        desenharFolha(graficos, 12, 5, 18, 3, 16, 7);
    }

    private void desenharKiwi(Graphics2D graficos) {
        Shape casca = new Ellipse2D.Double(3.5, 3.5, 17, 17);
        graficos.setPaint(new GradientPaint(
                5, 5, new Color(179, 126, 72),
                20, 20, new Color(83, 48, 30)));
        graficos.fill(casca);
        graficos.setColor(new Color(74, 44, 29));
        graficos.setStroke(new BasicStroke(0.8f));
        graficos.draw(casca);
        graficos.setColor(new Color(211, 166, 102));
        graficos.draw(new Ellipse2D.Double(5, 5, 14, 14));
        graficos.setPaint(new GradientPaint(
                8, 7, new Color(190, 242, 100),
                17, 17, new Color(101, 163, 13)));
        graficos.fill(new Ellipse2D.Double(6, 6, 12, 12));
        graficos.setColor(new Color(255, 247, 201));
        graficos.fill(new Ellipse2D.Double(10.3, 10.3, 3.4, 3.4));
        graficos.setColor(new Color(65, 48, 34));
        double[][] sementes = {
            {9, 8}, {12, 7.5}, {15, 8.5}, {8, 11}, {16, 11.5},
            {9, 15}, {12, 16}, {15, 14.5}
        };
        for (double[] semente : sementes) {
            graficos.fill(new Ellipse2D.Double(semente[0], semente[1], 1, 1.5));
        }
        desenharBrilho(graficos, 7, 7, 1.5, 3);
    }

    private void desenharFrutaEspecial(Graphics2D graficos) {
        Shape medalhao = new Ellipse2D.Double(3, 3, 18, 18);
        graficos.setPaint(new GradientPaint(
                4, 5, new Color(255, 248, 190),
                20, 20, new Color(217, 119, 6)));
        graficos.fill(medalhao);
        graficos.setColor(new Color(255, 247, 195, 220));
        graficos.setStroke(new BasicStroke(0.8f));
        graficos.draw(medalhao);
        Shape estrela = criarEstrela(12, 12, 7.5, 3.5);
        graficos.setPaint(new GradientPaint(
                8, 7, new Color(255, 255, 238),
                16, 17, new Color(251, 191, 36)));
        graficos.fill(estrela);
        graficos.setColor(new Color(155, 86, 4, 210));
        graficos.draw(estrela);
        graficos.setColor(Color.WHITE);
        graficos.fill(new Ellipse2D.Double(8, 7, 1.5, 1.5));
        graficos.fill(new Ellipse2D.Double(17, 10, 1, 1));
    }

    private void desenharCereja(Graphics2D graficos, double x, double y) {
        Shape fruta = new Ellipse2D.Double(x, y, 7, 7);
        graficos.setPaint(new GradientPaint(
                (float) x, (float) y, new Color(255, 125, 125),
                (float) x + 7, (float) y + 7, new Color(153, 10, 37)));
        graficos.fill(fruta);
        graficos.setColor(new Color(99, 17, 36, 210));
        graficos.setStroke(new BasicStroke(0.6f));
        graficos.draw(fruta);
        desenharBrilho(graficos, x + 1.3, y + 1.1, 1.5, 2);
    }

    private void desenharFolha(
            Graphics2D graficos, double x1, double y1, double x2, double y2, double x3, double y3) {
        Path2D.Double folha = new Path2D.Double();
        folha.moveTo(x1, y1);
        folha.quadTo(x2, y2, x3, y3);
        folha.quadTo(x2, y3, x1, y1);
        folha.closePath();
        graficos.setPaint(new GradientPaint(
                (float) x1, (float) y1, new Color(134, 239, 124),
                (float) x3, (float) y3, new Color(22, 101, 52)));
        graficos.fill(folha);
        graficos.setColor(new Color(20, 83, 45, 210));
        graficos.setStroke(new BasicStroke(0.55f));
        graficos.draw(folha);
    }

    private void desenharBrilho(
            Graphics2D graficos, double x, double y, double largura, double altura) {
        graficos.setColor(new Color(255, 255, 255, 185));
        graficos.fill(new Ellipse2D.Double(x, y, largura, altura));
    }

    private void preencherFruta(
            Graphics2D graficos, Shape forma, float x1, float y1, float x2, float y2) {
        graficos.setPaint(new GradientPaint(x1, y1, tipo.corClara, x2, y2, tipo.corEscura));
        graficos.fill(forma);
        graficos.setColor(colorComAlpha(tipo.corEscura, 190));
        graficos.setStroke(new BasicStroke(0.7f));
        graficos.draw(forma);
    }

    private static Color colorComAlpha(Color cor, int alpha) {
        return new Color(cor.getRed(), cor.getGreen(), cor.getBlue(), alpha);
    }

    private Shape criarEstrela(
            double centroX, double centroY, double raioExterno, double raioInterno) {
        Path2D.Double estrela = new Path2D.Double();
        for (int ponto = 0; ponto < 10; ponto++) {
            double angulo = -Math.PI / 2 + ponto * Math.PI / 5;
            double raio = ponto % 2 == 0 ? raioExterno : raioInterno;
            double x = centroX + Math.cos(angulo) * raio;
            double y = centroY + Math.sin(angulo) * raio;
            if (ponto == 0) {
                estrela.moveTo(x, y);
            } else {
                estrela.lineTo(x, y);
            }
        }
        estrela.closePath();
        return estrela;
    }

    public enum TipoFruta {
        MACA(
                new Color(255, 166, 160),
                new Color(220, 38, 38),
                new Color(248, 113, 113, 35)),
        LARANJA(
                new Color(255, 213, 128),
                new Color(234, 88, 12),
                new Color(251, 146, 60, 38)),
        LIMAO(
                new Color(254, 240, 138),
                new Color(202, 138, 4),
                new Color(250, 204, 21, 38)),
        UVA(
                new Color(216, 180, 254),
                new Color(109, 40, 217),
                new Color(168, 85, 247, 42)),
        BANANA(
                new Color(254, 240, 138),
                new Color(202, 138, 4),
                new Color(250, 204, 21, 38)),
        CEREJA(
                new Color(252, 165, 165),
                new Color(185, 28, 28),
                new Color(239, 68, 68, 38)),
        KIWI(
                new Color(217, 180, 120),
                new Color(120, 72, 38),
                new Color(132, 204, 22, 38)),
        ESPECIAL(
                new Color(254, 243, 199),
                new Color(217, 119, 6),
                new Color(250, 204, 21, 65));

        private final Color corClara;
        private final Color corEscura;
        private final Color aura;

        TipoFruta(Color corClara, Color corEscura, Color aura) {
            this.corClara = corClara;
            this.corEscura = corEscura;
            this.aura = aura;
        }
    }
}
