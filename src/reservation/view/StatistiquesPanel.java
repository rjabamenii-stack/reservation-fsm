package reservation.view;

import javax.swing.*;
import java.awt.*;
import java.util.LinkedHashMap;
import java.util.Map;

/** Histogramme du nombre de réservations acceptées par salle. */
public class StatistiquesPanel extends JPanel {
    private Map<String, double[]> donnees = new LinkedHashMap<>();

    public void setDonnees(Map<String, double[]> d) { donnees = d; repaint(); }

    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0;
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int w = getWidth(), h = getHeight(), marge = 50;
        g.setFont(new Font("SansSerif", Font.BOLD, 15));
        g.drawString("Nombre de réservations acceptées par salle", marge, 30);
        if (donnees.isEmpty()) return;
        double max = 1;
        for (double[] v : donnees.values()) max = Math.max(max, v[0]);
        int n = donnees.size(), largeur = (w - 2 * marge) / n, base = h - marge;
        int i = 0;
        g.setFont(new Font("SansSerif", Font.PLAIN, 12));
        for (Map.Entry<String, double[]> e : donnees.entrySet()) {
            int haut = (int) ((base - 60) * e.getValue()[0] / max);
            int x = marge + i * largeur + largeur / 6;
            g.setColor(UI.BLEU);
            g.fillRect(x, base - haut, largeur * 2 / 3, haut);
            g.setColor(Color.BLACK);
            g.drawString(String.valueOf((int) e.getValue()[0]), x + largeur / 3 - 4, base - haut - 5);
            g.drawString(e.getKey(), x, base + 18);
            i++;
        }
        g.drawLine(marge, base, w - marge, base);
    }
}
