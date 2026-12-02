/*
 * Lucrarea de laborator nr. 5 - PCD
 * Tema: Pool-uri de fire de executie in Java. Sincronizarea thread-urilor.
 * Varianta 2:
 *   X = 3 producatori, Y = 4 consumatori, Z = 2 obiecte pentru fiecare consumator,
 *   D = 5 (dimensiunea depozitului), obiecte = numere impare,
 *   F = fiecare producator produce cate 2 obiecte deodata.
 *
 * Total obiecte = Y * Z = 4 * 2 = 8.
 *
 * Sincronizare: ReentrantLock + 2 Condition (poateProduce / poateConsuma),
 * firele ruleaza intr-un pool fix (Executors.newFixedThreadPool).
 *
 * Realizat de: Diacov Anatol si Borodachi Catalin, grupa CR-242.
 */

import javax.swing.*;
import javax.swing.border.TitledBorder;
import java.awt.*;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

public class Lab5 {

    // ===================== Datele variantei 2 =====================
    static final int X = 3;          // producatori
    static final int Y = 4;          // consumatori
    static final int Z = 2;          // cate obiecte trebuie sa ia fiecare consumator
    static final int D = 5;          // dimensiunea depozitului
    static final int F = 2;          // cate obiecte produce un producator deodata
    static final int TOTAL = Y * Z;  // 8 obiecte in total

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new Fereastra().setVisible(true));
    }

    /** Porneste producatorii si consumatorii in pool (apelat din GUI, pe un fir separat). */
    static void ruleaza(Fereastra gui) {
        Depozit depozit = new Depozit(gui);
        ExecutorService pool = Executors.newFixedThreadPool(X + Y);

        // consumatorii pornesc primii -> la inceput gasesc depozitul gol si asteapta
        for (int i = 1; i <= Y; i++) {
            pool.execute(new Consumator(i, depozit));
        }
        for (int i = 1; i <= X; i++) {
            pool.execute(new Producator(i, depozit));
        }

        pool.shutdown(); // nu mai primeste sarcini noi, le termina pe cele pornite
        try {
            if (!pool.awaitTermination(1, TimeUnit.MINUTES)) {
                pool.shutdownNow();
                gui.log("Pool-ul nu s-a terminat in timp util, a fost oprit fortat.");
            }
        } catch (InterruptedException e) {
            pool.shutdownNow();
            Thread.currentThread().interrupt();
        }

        gui.log("========== RAPORT FINAL ==========");
        gui.log("Total produse: " + depozit.getProduse() + ", total consumate: " + depozit.getConsumate());
        gui.log("Toate firele din pool s-au terminat.");
        gui.log("Lucrarea a fost efectuata de: Diacov Anatol si Borodachi Catalin, grupa CR-242.");
        gui.gata();
    }

    // =====================================================================
    // DEPOZITUL COMUN - aici se face sincronizarea
    // =====================================================================
    static class Depozit {
        private final Queue<Integer> obiecte = new ArrayDeque<>();
        private final ReentrantLock lock = new ReentrantLock(true); // fair: firele intra pe rand
        private final Condition poateProduce = lock.newCondition();
        private final Condition poateConsuma = lock.newCondition();

        private int produse = 0;
        private int consumate = 0;
        private final Fereastra gui;

        Depozit(Fereastra gui) {
            this.gui = gui;
        }

        /** Producatorul pune F obiecte deodata. Intoarce false cand nu mai e nimic de produs. */
        boolean produce(int id) throws InterruptedException {
            lock.lock();
            try {
                // asteapta cat timp nu incap F obiecte si inca mai e de produs
                while (obiecte.size() + F > D && produse < TOTAL) {
                    gui.log("[Producator " + id + "] Depozitul e PLIN (" + obiecte.size() + "/" + D
                            + ", nu incap " + F + " obiecte), astept...");
                    poateProduce.await();
                }
                if (produse >= TOTAL) {
                    poateProduce.signalAll(); // trezim si ceilalti producatori ca sa se opreasca
                    return false;
                }

                StringBuilder valori = new StringBuilder();
                for (int i = 0; i < F; i++) {
                    int impar = ThreadLocalRandom.current().nextInt(50) * 2 + 1; // 1, 3, ..., 99
                    obiecte.add(impar);
                    valori.append(impar).append(' ');
                }
                produse += F;
                gui.log("[Producator " + id + "] a produs: " + valori
                        + "| total produse: " + produse + "/" + TOTAL
                        + " | in depozit: " + obiecte.size() + "/" + D);
                gui.actualizeazaDepozit(new ArrayList<>(obiecte));
                gui.producatorAProdus(id, F);

                poateConsuma.signalAll(); // sunt obiecte noi -> trezim consumatorii
                if (produse >= TOTAL) {
                    poateProduce.signalAll();
                }
                return true;
            } finally {
                lock.unlock();
            }
        }

        /** Consumatorul ia un obiect din depozit (asteapta daca e gol). */
        int consume(int id) throws InterruptedException {
            lock.lock();
            try {
                while (obiecte.isEmpty()) {
                    gui.log("[Consumator " + id + "] Depozitul e GOL, astept...");
                    poateConsuma.await();
                }
                int valoare = obiecte.remove();
                consumate++;
                gui.log("[Consumator " + id + "] a consumat: " + valoare
                        + " | total consumate: " + consumate + "/" + TOTAL
                        + " | in depozit: " + obiecte.size() + "/" + D);
                gui.actualizeazaDepozit(new ArrayList<>(obiecte));

                poateProduce.signalAll(); // s-a eliberat loc -> trezim producatorii
                return valoare;
            } finally {
                lock.unlock();
            }
        }

        int getProduse() {
            lock.lock();
            try { return produse; } finally { lock.unlock(); }
        }

        int getConsumate() {
            lock.lock();
            try { return consumate; } finally { lock.unlock(); }
        }
    }

    // =====================================================================
    // PRODUCATOR - sarcina (Runnable) trimisa in pool
    // =====================================================================
    static class Producator implements Runnable {
        private final int id;
        private final Depozit depozit;

        Producator(int id, Depozit depozit) {
            this.id = id;
            this.depozit = depozit;
        }

        @Override
        public void run() {
            try {
                while (depozit.produce(id)) { // cat timp mai e ceva de produs
                    Thread.sleep(400);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            depozit.gui.log("[Producator " + id + "] s-a oprit (s-au produs toate cele " + TOTAL + " obiecte).");
        }
    }

    // =====================================================================
    // CONSUMATOR - ia exact Z obiecte, apoi e "indestulat"
    // =====================================================================
    static class Consumator implements Runnable {
        private final int id;
        private final Depozit depozit;

        Consumator(int id, Depozit depozit) {
            this.id = id;
            this.depozit = depozit;
        }

        @Override
        public void run() {
            try {
                for (int luate = 1; luate <= Z; luate++) {
                    int valoare = depozit.consume(id);
                    depozit.gui.consumatorAConsumat(id, luate, valoare);
                    Thread.sleep(700);
                }
                depozit.gui.log("[Consumator " + id + "] a fost indestulat cu " + Z + " obiecte!");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    // =====================================================================
    // INTERFATA GRAFICA
    // =====================================================================
    static class Fereastra extends JFrame {
        private final JLabel[] celule = new JLabel[D];
        private final JLabel[] etProducatori = new JLabel[X];
        private final int[] producatoriTotal = new int[X];
        private final JLabel[] etConsumatori = new JLabel[Y];
        private final JProgressBar[] bareConsumatori = new JProgressBar[Y];
        private final JTextArea jurnal = new JTextArea();
        private final JButton start = new JButton("Start");

        Fereastra() {
            super("Lab 5 - Producator / Consumator (varianta 2)");
            setDefaultCloseOperation(EXIT_ON_CLOSE);
            setLayout(new BorderLayout(8, 8));

            // --- sus: parametrii + butonul Start
            JPanel sus = new JPanel(new FlowLayout(FlowLayout.LEFT));
            sus.add(new JLabel("X = " + X + " producatori,  Y = " + Y + " consumatori,  Z = " + Z
                    + ",  D = " + D + ",  F = " + F + ",  obiecte: numere impare"));
            sus.add(start);
            add(sus, BorderLayout.NORTH);

            // --- centru: depozitul
            JPanel panouDepozit = new JPanel(new GridLayout(1, D, 6, 6));
            panouDepozit.setBorder(new TitledBorder("Depozit (" + D + " locuri)"));
            for (int i = 0; i < D; i++) {
                celule[i] = new JLabel("", SwingConstants.CENTER);
                celule[i].setOpaque(true);
                celule[i].setFont(celule[i].getFont().deriveFont(Font.BOLD, 20f));
                celule[i].setPreferredSize(new Dimension(70, 60));
                celule[i].setBorder(BorderFactory.createLineBorder(Color.GRAY));
                panouDepozit.add(celule[i]);
            }
            actualizeazaDepozit(new ArrayList<>());

            // --- producatori si consumatori
            JPanel panouProd = new JPanel(new GridLayout(X, 1));
            panouProd.setBorder(new TitledBorder("Producatori"));
            for (int i = 0; i < X; i++) {
                etProducatori[i] = new JLabel("Producator " + (i + 1) + ": 0 obiecte produse");
                panouProd.add(etProducatori[i]);
            }

            JPanel panouCons = new JPanel(new GridLayout(Y, 2, 6, 2));
            panouCons.setBorder(new TitledBorder("Consumatori (fiecare are nevoie de " + Z + ")"));
            for (int i = 0; i < Y; i++) {
                etConsumatori[i] = new JLabel("Consumator " + (i + 1) + ": -");
                bareConsumatori[i] = new JProgressBar(0, Z);
                bareConsumatori[i].setStringPainted(true);
                bareConsumatori[i].setString("0/" + Z);
                panouCons.add(etConsumatori[i]);
                panouCons.add(bareConsumatori[i]);
            }

            JPanel centru = new JPanel(new BorderLayout(6, 6));
            centru.add(panouDepozit, BorderLayout.NORTH);
            JPanel fire = new JPanel(new GridLayout(1, 2, 6, 6));
            fire.add(panouProd);
            fire.add(panouCons);
            centru.add(fire, BorderLayout.CENTER);
            add(centru, BorderLayout.CENTER);

            // --- jos: jurnalul
            jurnal.setEditable(false);
            jurnal.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
            JScrollPane scroll = new JScrollPane(jurnal);
            scroll.setBorder(new TitledBorder("Jurnal"));
            scroll.setPreferredSize(new Dimension(850, 300));
            add(scroll, BorderLayout.SOUTH);

            start.addActionListener(e -> {
                start.setEnabled(false);
                reseteaza();
                new Thread(() -> ruleaza(this), "Coordonator").start(); // nu blocam firul GUI
            });

            pack();
            setLocationRelativeTo(null);
        }

        private void reseteaza() {
            jurnal.setText("");
            actualizeazaDepozit(new ArrayList<>());
            for (int i = 0; i < X; i++) {
                producatoriTotal[i] = 0;
                etProducatori[i].setText("Producator " + (i + 1) + ": 0 obiecte produse");
            }
            for (int i = 0; i < Y; i++) {
                etConsumatori[i].setText("Consumator " + (i + 1) + ": -");
                bareConsumatori[i].setValue(0);
                bareConsumatori[i].setString("0/" + Z);
            }
        }

        // Metodele de mai jos pot fi apelate din orice fir; actualizarea GUI se face pe firul Swing.

        void log(String mesaj) {
            System.out.println(mesaj);
            SwingUtilities.invokeLater(() -> {
                jurnal.append(mesaj + "\n");
                jurnal.setCaretPosition(jurnal.getDocument().getLength());
            });
        }

        void actualizeazaDepozit(List<Integer> continut) {
            SwingUtilities.invokeLater(() -> {
                for (int i = 0; i < D; i++) {
                    if (i < continut.size()) {
                        celule[i].setText(String.valueOf(continut.get(i)));
                        celule[i].setBackground(new Color(255, 214, 140));
                    } else {
                        celule[i].setText("");
                        celule[i].setBackground(Color.WHITE);
                    }
                }
            });
        }

        void producatorAProdus(int id, int cate) {
            SwingUtilities.invokeLater(() -> {
                producatoriTotal[id - 1] += cate;
                etProducatori[id - 1].setText("Producator " + id + ": "
                        + producatoriTotal[id - 1] + " obiecte produse");
            });
        }

        void consumatorAConsumat(int id, int luate, int valoare) {
            SwingUtilities.invokeLater(() -> {
                bareConsumatori[id - 1].setValue(luate);
                bareConsumatori[id - 1].setString(luate + "/" + Z);
                etConsumatori[id - 1].setText("Consumator " + id + ": ultimul " + valoare
                        + (luate == Z ? "  (indestulat)" : ""));
            });
        }

        void gata() {
            SwingUtilities.invokeLater(() -> start.setEnabled(true));
        }
    }
}
