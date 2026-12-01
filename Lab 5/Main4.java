// Lucrarea de laborator nr. 4 - Sincronizarea thread-urilor in Java (varianta cu POOL)
// Varianta 7: X = 3 producatori, Y = 3 consumatori, Z = 5 obiecte per consumator,
//             D = 6 (capacitatea depozitului), obiecte = vocale,
//             F = 2 (fiecare producator pune cate 2 obiecte o data).
//
// - firele sunt rulate printr-un pool (ExecutorService);
// - sincronizarea se face cu ReentrantLock + Condition (poateProduce / poateConsuma);
// - depozitul este o colectie (ArrayDeque), nu un tablou;
// - producatorii produc exact Y*Z = 15 vocale, consumatorii le consuma pe toate
//   (la final depozitul este gol).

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
import javax.swing.*;

public class Main4 {
    static final int X = 3;          // numarul de producatori
    static final int Y = 3;          // numarul de consumatori
    static final int Z = 5;          // cate obiecte consuma fiecare consumator
    static final int D = 6;          // capacitatea depozitului
    static final int F = 2;          // cate obiecte pune un producator o data
    static final int TOTAL = Y * Z;  // cate obiecte trebuie produse in total
    static final char[] VOCALE = {'A', 'E', 'I', 'O', 'U'};

    public static void main(String[] args) {
        if (GraphicsEnvironment.isHeadless()) {
            pornesteSimularea(null);          // fara ecran: doar consola
        } else {
            SwingUtilities.invokeLater(() -> new Fereastra().setVisible(true));
        }
    }

    // Porneste pool-ul intr-un fir separat ca sa nu blocheze interfata grafica.
    static void pornesteSimularea(Fereastra gui) {
        new Thread(() -> {
            Depozit depozit = new Depozit(D, TOTAL, gui);
            ExecutorService pool = Executors.newFixedThreadPool(X + Y);

            for (int i = 0; i < X; i++) {
                pool.execute(new Producator(i, depozit, gui));
            }
            for (int i = 0; i < Y; i++) {
                pool.execute(new Consumator(i, depozit, gui));
            }

            pool.shutdown();          // nu mai primim sarcini noi, cele pornite continua
            try {
                if (!pool.awaitTermination(1, TimeUnit.MINUTES)) {
                    pool.shutdownNow();
                    Jurnal.scrie(gui, "Firele de executie s-au terminat fortat");
                }
            } catch (InterruptedException e) {
                pool.shutdownNow();
            }

            Jurnal.scrie(gui, "=== Toti consumatorii au primit cate " + Z
                    + " vocale. Depozit: " + depozit.continut() + ". Programul s-a terminat. ===");
            if (gui != null) gui.simulareTerminata();
        }, "Coordonator").start();
    }
}

// Resursa comuna. Toata sincronizarea se face aici, cu lock + conditii.
class Depozit {
    private final Queue<Character> obiecte = new ArrayDeque<>();   // colectie, nu tablou
    private final int capacitate;
    private final int totalDeProdus;
    private final Fereastra gui;

    private int produse = 0;

    private final ReentrantLock lock = new ReentrantLock(true);
    private final Condition poateProduce = lock.newCondition();
    private final Condition poateConsuma = lock.newCondition();

    Depozit(int capacitate, int totalDeProdus, Fereastra gui) {
        this.capacitate = capacitate;
        this.totalDeProdus = totalDeProdus;
        this.gui = gui;
    }

    // Producatorul produce si pune F vocale deodata (sau cate au mai ramas pana la total).
    // Intoarce numarul de vocale puse, sau 0 daca s-a atins totalul (producatorul se opreste).
    public int produce(String nume) throws InterruptedException {
        lock.lock();
        try {
            int cate;
            boolean aAnuntat = false;
            while (true) {
                int ramase = totalDeProdus - produse;
                if (ramase <= 0) {
                    poateProduce.signalAll();     // ceilalti producatori sa afle ca s-a terminat
                    return 0;
                }
                cate = Math.min(Main4.F, ramase);
                if (obiecte.size() + cate <= capacitate) break;
                if (!aAnuntat) {
                    Jurnal.scrie(gui, nume + " asteapta: depozitul este PLIN, nu are loc pentru "
                            + cate + " vocale (" + obiecte.size() + "/" + capacitate + ")");
                    aAnuntat = true;
                }
                poateProduce.await();
            }

            List<Character> noi = new ArrayList<>();
            for (int i = 0; i < cate; i++) {
                noi.add(Main4.VOCALE[ThreadLocalRandom.current().nextInt(Main4.VOCALE.length)]);
            }
            obiecte.addAll(noi);
            produse += cate;
            Jurnal.scrie(gui, nume + " a produs si a pus in depozit: " + noi
                    + "  -> depozit " + obiecte + "  (total produse " + produse + "/" + totalDeProdus + ")");
            if (obiecte.size() == capacitate) {
                Jurnal.scrie(gui, "Depozitul este plin " + obiecte.size() + "/" + capacitate);
            }
            if (gui != null) gui.afiseazaDepozit(new ArrayList<>(obiecte));
            poateConsuma.signalAll();     // trezim consumatorii
            return cate;
        } finally {
            lock.unlock();
        }
    }

    // Consumatorul ia o vocala. Asteapta cat timp depozitul este gol.
    public char consuma(String nume) throws InterruptedException {
        lock.lock();
        try {
            if (obiecte.isEmpty()) {
                Jurnal.scrie(gui, nume + " asteapta: depozitul este GOL");
            }
            while (obiecte.isEmpty()) {
                poateConsuma.await();
            }
            char obiect = obiecte.remove();
            Jurnal.scrie(gui, nume + " a luat din depozit: " + obiect + "  -> depozit " + obiecte);
            if (obiecte.isEmpty()) {
                Jurnal.scrie(gui, "Depozitul este gol");
            }
            if (gui != null) gui.afiseazaDepozit(new ArrayList<>(obiecte));
            poateProduce.signalAll();     // trezim producatorii care asteapta loc
            return obiect;
        } finally {
            lock.unlock();
        }
    }

    public String continut() {
        lock.lock();
        try {
            return obiecte.isEmpty() ? "gol" : obiecte.toString();
        } finally {
            lock.unlock();
        }
    }
}

class Producator implements Runnable {
    private final int index;
    private final String nume;
    private final Depozit depozit;
    private final Fereastra gui;

    Producator(int index, Depozit depozit, Fereastra gui) {
        this.index = index;
        this.nume = "Producatorul " + (index + 1);
        this.depozit = depozit;
        this.gui = gui;
    }

    @Override
    public void run() {
        int totalProduse = 0;
        try {
            int puse;
            while ((puse = depozit.produce(nume)) > 0) {
                totalProduse += puse;
                if (gui != null) gui.actualizeazaProducator(index, totalProduse);
                Thread.sleep(ThreadLocalRandom.current().nextInt(200, 700));
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        Jurnal.scrie(gui, nume + " s-a finalizat dupa " + totalProduse + " vocale produse.");
    }
}

class Consumator implements Runnable {
    private final int index;
    private final String nume;
    private final Depozit depozit;
    private final Fereastra gui;

    Consumator(int index, Depozit depozit, Fereastra gui) {
        this.index = index;
        this.nume = "Consumatorul " + (index + 1);
        this.depozit = depozit;
        this.gui = gui;
    }

    @Override
    public void run() {
        StringBuilder primite = new StringBuilder();
        try {
            for (int i = 1; i <= Main4.Z; i++) {
                char v = depozit.consuma(nume);
                primite.append(v);
                Jurnal.scrie(gui, nume + " a consumat " + v + " (" + i + "/" + Main4.Z + ")");
                if (gui != null) gui.actualizeazaConsumator(index, i);
                Thread.sleep(ThreadLocalRandom.current().nextInt(300, 1100));
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return;
        }
        Jurnal.scrie(gui, nume + " este indestulat cu " + Main4.Z + " vocale: " + primite);
    }
}

// Scrie mesajele in consola si, daca exista, in fereastra.
class Jurnal {
    static synchronized void scrie(Fereastra gui, String mesaj) {
        System.out.println(mesaj);
        if (gui != null) gui.adaugaInJurnal(mesaj);
    }
}

// Interfata grafica (Swing). Componentele Swing se modifica doar din firul
// grafic, de aceea toate actualizarile trec prin SwingUtilities.invokeLater.
class Fereastra extends JFrame {
    private final JLabel[] sloturi = new JLabel[Main4.D];
    private final JLabel[] producatori = new JLabel[Main4.X];
    private final JProgressBar[] consumatori = new JProgressBar[Main4.Y];
    private final JLabel stare = new JLabel("Depozit: 0/" + Main4.D);
    private final JTextArea jurnal = new JTextArea(20, 80);
    private final JButton start = new JButton("Start");

    Fereastra() {
        super("Lab 4 - Producator / Consumator cu pool (varianta 7: vocale)");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLayout(new BorderLayout(8, 8));

        // depozitul
        JPanel panouDepozit = new JPanel(new FlowLayout(FlowLayout.CENTER, 6, 6));
        panouDepozit.setBorder(BorderFactory.createTitledBorder("Depozit (capacitate " + Main4.D + ")"));
        for (int i = 0; i < sloturi.length; i++) {
            sloturi[i] = new JLabel(" ", SwingConstants.CENTER);
            sloturi[i].setPreferredSize(new Dimension(50, 50));
            sloturi[i].setFont(new Font(Font.SANS_SERIF, Font.BOLD, 24));
            sloturi[i].setOpaque(true);
            sloturi[i].setBackground(Color.WHITE);
            sloturi[i].setBorder(BorderFactory.createLineBorder(Color.GRAY));
            panouDepozit.add(sloturi[i]);
        }
        panouDepozit.add(stare);

        // producatori si consumatori
        JPanel panouFire = new JPanel(new GridLayout(1, 2, 8, 8));
        JPanel pp = new JPanel(new GridLayout(Main4.X, 1));
        pp.setBorder(BorderFactory.createTitledBorder("Producatori (total " + Main4.TOTAL + " vocale)"));
        for (int i = 0; i < producatori.length; i++) {
            producatori[i] = new JLabel();
            pp.add(producatori[i]);
        }
        JPanel pc = new JPanel(new GridLayout(Main4.Y, 1));
        pc.setBorder(BorderFactory.createTitledBorder("Consumatori (cate " + Main4.Z + " vocale)"));
        for (int i = 0; i < consumatori.length; i++) {
            consumatori[i] = new JProgressBar(0, Main4.Z);
            consumatori[i].setStringPainted(true);
            pc.add(consumatori[i]);
        }
        panouFire.add(pp);
        panouFire.add(pc);

        JPanel sus = new JPanel(new BorderLayout());
        sus.add(panouDepozit, BorderLayout.NORTH);
        sus.add(panouFire, BorderLayout.CENTER);

        jurnal.setEditable(false);
        jurnal.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));

        start.addActionListener(e -> {
            start.setEnabled(false);
            reseteaza();
            Main4.pornesteSimularea(this);
        });

        add(sus, BorderLayout.NORTH);
        add(new JScrollPane(jurnal), BorderLayout.CENTER);
        add(start, BorderLayout.SOUTH);
        reseteaza();
        pack();
        setLocationRelativeTo(null);
    }

    private void reseteaza() {
        jurnal.setText("");
        afiseazaDepozitDirect(new ArrayList<>());
        for (int i = 0; i < producatori.length; i++) producatori[i].setText("Producatorul " + (i + 1) + ": 0 vocale produse");
        for (int i = 0; i < consumatori.length; i++) {
            consumatori[i].setValue(0);
            consumatori[i].setString("Consumatorul " + (i + 1) + ": 0/" + Main4.Z);
        }
    }

    void adaugaInJurnal(String mesaj) {
        SwingUtilities.invokeLater(() -> {
            jurnal.append(mesaj + "\n");
            jurnal.setCaretPosition(jurnal.getDocument().getLength());
        });
    }

    void afiseazaDepozit(List<Character> copie) {
        SwingUtilities.invokeLater(() -> afiseazaDepozitDirect(copie));
    }

    private void afiseazaDepozitDirect(List<Character> copie) {
        for (int i = 0; i < sloturi.length; i++) {
            boolean ocupat = i < copie.size();
            sloturi[i].setText(ocupat ? String.valueOf(copie.get(i)) : " ");
            sloturi[i].setBackground(ocupat ? new Color(255, 220, 120) : Color.WHITE);
        }
        String text = "Depozit: " + copie.size() + "/" + Main4.D;
        if (copie.isEmpty()) text += " (GOL)";
        else if (copie.size() == Main4.D) text += " (PLIN)";
        stare.setText(text);
    }

    void actualizeazaProducator(int i, int total) {
        SwingUtilities.invokeLater(() ->
                producatori[i].setText("Producatorul " + (i + 1) + ": " + total + " vocale produse"));
    }

    void actualizeazaConsumator(int i, int luate) {
        SwingUtilities.invokeLater(() -> {
            consumatori[i].setValue(luate);
            consumatori[i].setString("Consumatorul " + (i + 1) + ": " + luate + "/" + Main4.Z);
        });
    }

    void simulareTerminata() {
        SwingUtilities.invokeLater(() -> start.setEnabled(true));
    }
}