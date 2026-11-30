import javax.swing.*;
import java.util.Queue;
import java.util.concurrent.*;
import java.util.concurrent.locks.ReentrantLock;

public class lab5 {
    public static final int X = 2;
    public static final int Y = 5;
    public static final int Z = 3;
    public static final int D = 12;
    public static final int F = 2;

    static JTextArea sharedTextArea;
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("Producator-Consumator - Pool-uri, Semafoare, ReentrantLock");
            frame.setSize(900, 600);
            JTextArea textArea = new JTextArea();
            textArea.setEditable(false);
            frame.add(new JScrollPane(textArea));
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setVisible(true);
            sharedTextArea = textArea;
            log("Datele problemei (X=" + X + ", Y=" + Y + ", Z=" + Z + ", D=" + D + ") \n");
            new Thread(lab5::runSimulation).start();
        });
    }

    private static void runSimulation() {
        int total = Y * Z;
        Depozit depozit = new Depozit(D, total);

        ExecutorService poolProducatori = Executors.newFixedThreadPool(X);
        ExecutorService poolConsumatori = Executors.newFixedThreadPool(Y);

        for (int i = 1; i <= X; i++) poolProducatori.submit(new Producator(depozit, i, F));
        for (int i = 1; i <= Y; i++) poolConsumatori.submit(new Consumator(depozit, i, Z));

        poolProducatori.shutdown();
        poolConsumatori.shutdown();

        new Thread(() -> {
            try {
                poolProducatori.awaitTermination(1, TimeUnit.HOURS);
                poolConsumatori.awaitTermination(1, TimeUnit.HOURS);
                log("\nToate obiectele au fost produse si consumate. Program terminat.\n");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }).start();
    }

    public static void log(String msg) {
        JTextArea ta = sharedTextArea;
        if (ta != null) {
            SwingUtilities.invokeLater(() -> {
                ta.append(msg);
                ta.setCaretPosition(ta.getDocument().getLength());
            });
        }
    }

    // pauza fara sleep: asteptare cu timeout pe un semafor care nu primeste niciodata permise
    public static void pauza(int maxMs) throws InterruptedException {
        int ms = ThreadLocalRandom.current().nextInt(maxMs);
        new Semaphore(0).tryAcquire(ms, TimeUnit.MILLISECONDS);
    }
}

class Depozit {
    private final Queue<Integer> buffer = new ConcurrentLinkedQueue<>();
    private final Semaphore empty;
    private final Semaphore full = new Semaphore(0);
    private final ReentrantLock lock = new ReentrantLock();
    private final ReentrantLock logLock = new ReentrantLock();

    private final int total;
    private int produse = 0;

    public Depozit(int dimensiune, int total) {
        this.empty = new Semaphore(dimensiune);
        this.total = total;
    }

    // rezerva dreptul de a produce un obiect; false daca s-a atins totalul
    public boolean rezerva() {
        lock.lock();
        try {
            if (produse >= total) return false;
            produse++;
            return true;
        } finally {
            lock.unlock();
        }
    }

    public void produce(int valoare, int idProducator) throws InterruptedException {
        if (!empty.tryAcquire()) {
            lab5.log(">>> Depozitul este PLIN. Producatorul " + idProducator + " asteapta...\n");
            empty.acquire();
        }
        // operatia si mesajul sunt atomice: nimeni nu se poate intercala intre ele
        logLock.lock();
        try {
            buffer.add(valoare);
            lab5.log("Producatorul " + idProducator + " a produs: " + valoare +
                    " (in depozit: " + buffer.size() + ")\n");
        } finally {
            logLock.unlock();
        }
        full.release(); // consumatorii sunt anuntati abia DUPA ce s-a afisat mesajul
    }

    public int consuma(int idConsumator, int consumatLocal, int deConsum) throws InterruptedException {
        if (!full.tryAcquire()) {
            lab5.log("<<< Depozitul este GOL. Consumatorul " + idConsumator + " asteapta...\n");
            full.acquire();
        }
        int valoare;
        logLock.lock();
        try {
            valoare = buffer.poll();
            lab5.log("Consumatorul " + idConsumator + " a consumat: " + valoare +
                    " (consumat local: " + consumatLocal + "/" + deConsum +
                    ", in depozit: " + buffer.size() + ")\n");
        } finally {
            logLock.unlock();
        }
        empty.release(); // producatorii sunt anuntati abia DUPA mesaj
        return valoare;
    }

    public int size() { return buffer.size(); }
}

class Producator implements Runnable {
    private final Depozit depozit;
    private final int id;
    private final int batchSize;

    public Producator(Depozit d, int id, int batchSize) {
        this.depozit = d;
        this.id = id;
        this.batchSize = batchSize;
    }

    private int genereazaNumarPar() {
        return 10 + ThreadLocalRandom.current().nextInt(45) * 2; // pare intre 10 si 98
    }

    @Override
    public void run() {
        try {
            while (true) {
                for (int i = 0; i < batchSize; i++) {
                    if (!depozit.rezerva()) {
                        lab5.log("Producatorul " + id + " se opreste (nu mai sunt necesare obiecte).\n");
                        return;
                    }
                    depozit.produce(genereazaNumarPar(), id);
                    lab5.pauza(400);
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}

class Consumator implements Runnable {
    private final Depozit depozit;
    private final int id;
    private final int deConsum;

    public Consumator(Depozit d, int id, int deConsum) {
        this.depozit = d;
        this.id = id;
        this.deConsum = deConsum;
    }



    @Override
    public void run() {
        int consumate = 0;
        try {
            while (consumate < deConsum) {
                depozit.consuma(id, consumate + 1, deConsum);
                consumate++;
                lab5.pauza(500);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        lab5.log("Consumatorul " + id + " s-a indestulat cu " + consumate + " obiecte si se opreste.\n");
    }
}
