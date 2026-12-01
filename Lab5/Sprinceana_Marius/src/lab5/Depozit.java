package lab5;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Consumer;

/**
 * Depozitul comun de capacitate D.
 *
 * Obiectele se păstrează într-o colecție SIMPLĂ (ArrayDeque), care nu este sincronizată singură
 * (nu se folosește BlockingQueue). Producătorii și consumatorii se sincronizează prin clase de
 * sincronizare din java.util.concurrent.locks - fără synchronized, wait() și notify():
 *
 *  - lacat     - ReentrantLock: doar un fir lucrează cu colecția la un moment dat;
 *  - nuEstePlin - Condition: aici așteaptă producătorii când nu sunt 2 locuri libere;
 *  - nuEsteGol  - Condition: aici așteaptă consumatorii când depozitul este gol.
 *
 * Lacătul este „echitabil” (fair = true): firele îl primesc în ordinea sosirii, deci niciun
 * producător sau consumator nu rămâne blocat la nesfârșit.
 */
final class Depozit {

    private final int capacitate;
    private final Deque<Character> obiecte = new ArrayDeque<>();

    private final ReentrantLock lacat = new ReentrantLock(true);
    private final Condition nuEstePlin = lacat.newCondition();
    private final Condition nuEsteGol = lacat.newCondition();

    private int produse, consumate; // se modifică doar când firul deține lacătul

    private final Consumer<String> jurnal;
    private final Consumer<String> stare;

    /**
     * @param jurnal primește mesajele despre producere, consumare și cazurile „gol” / „plin”
     * @param stare  primește conținutul depozitului după fiecare modificare
     */
    Depozit(int capacitate, Consumer<String> jurnal, Consumer<String> stare) {
        this.capacitate = capacitate;
        this.jurnal = jurnal;
        this.stare = stare;
    }

    // ===================== Sincronizarea producătorului =====================

    /** Producătorul pune deodată F = 2 obiecte; dacă nu sunt 2 locuri libere, firul așteaptă. */
    void pune(String producator, char a, char b) throws InterruptedException {
        lacat.lockInterruptibly(); // intrare în secțiunea critică
        try {
            if (obiecte.size() + 2 > capacitate) {
                jurnal.accept("!!! Depozitul este PLIN (" + obiecte.size() + "/" + capacitate + ") - "
                        + producator + " așteaptă 2 locuri libere");
            }
            while (obiecte.size() + 2 > capacitate) {
                nuEstePlin.await(); // eliberează lacătul și așteaptă până un consumator ia un obiect
            }
            obiecte.addLast(a);
            obiecte.addLast(b);
            produse += 2;
            jurnal.accept(producator + " a pus: " + a + ", " + b + "   | total produse: " + produse + continut());
            stare.accept(sir());
            nuEsteGol.signalAll(); // au apărut 2 obiecte: trezește consumatorii care așteaptă
        } finally {
            lacat.unlock(); // ieșire din secțiunea critică (și la excepție)
        }
    }

    // ===================== Sincronizarea consumatorului =====================

    /** Consumatorul ia câte UN obiect; dacă depozitul este gol, firul așteaptă. */
    char ia(String consumator) throws InterruptedException {
        lacat.lockInterruptibly();
        try {
            if (obiecte.isEmpty()) {
                jurnal.accept("!!! Depozitul este GOL - " + consumator + " așteaptă");
            }
            while (obiecte.isEmpty()) {
                nuEsteGol.await(); // eliberează lacătul și așteaptă până un producător pune obiecte
            }
            char obiect = obiecte.removeFirst();
            consumate++;
            jurnal.accept(consumator + " a consumat: " + obiect + " | total consumate: " + consumate + continut());
            stare.accept(sir());
            nuEstePlin.signalAll(); // s-a eliberat un loc: producătorii verifică din nou dacă încap 2 obiecte
            return obiect;
        } finally {
            lacat.unlock();
        }
    }

    // ===================== Afișare =====================

    String rezumat() throws InterruptedException {
        if (!lacat.tryLock(1, TimeUnit.SECONDS)) {
            return "depozitul este ocupat";
        }
        try {
            return "total produse: " + produse + ", total consumate: " + consumate
                    + ", rămase în depozit: " + obiecte.size();
        } finally {
            lacat.unlock();
        }
    }

    private String continut() {
        return " | depozit " + obiecte.size() + "/" + capacitate + ": " + sir();
    }

    private String sir() {
        StringBuilder sb = new StringBuilder();
        for (char c : obiecte) {
            sb.append(c);
        }
        return sb.toString();
    }
}
