package lab5;

import java.util.LinkedList;
import java.util.List;
import java.util.concurrent.Semaphore;
import java.util.function.Consumer;

/**
 * Depozitul comun de capacitate D.
 *
 * Obiectele se păstrează într-o colecție SIMPLĂ (LinkedList), care nu este sincronizată singură
 * (nu se folosește BlockingQueue). Producătorii și consumatorii se sincronizează prin clase de
 * sincronizare din java.util.concurrent - trei semafoare - fără synchronized, wait() și notify():
 *
 *  - locuriLibere       - câte locuri libere are depozitul (la început D);
 *                         producătorul ia 2 permise (pune 2 obiecte), consumatorul eliberează câte 1;
 *  - obiecteDisponibile - câte obiecte se pot lua (la început 0);
 *                         consumatorul ia câte 1 permis, producătorul eliberează 2;
 *  - mutex              - semafor binar (1 permis): doar un fir modifică lista la un moment dat.
 *
 * Împărțirea lucrului în echipă:
 *  - pune(...) - sincronizarea producătorilor (Cornos Ilie):     semaforul locuriLibere
 *  - ia(...)   - sincronizarea consumatorilor (Spranceana Marius): semaforul obiecteDisponibile
 *  - mutex     - comun, protejează lista în ambele metode
 *
 * Semafoarele sunt create „echitabile” (fair = true): firele care așteaptă primesc permisele
 * în ordinea sosirii, deci niciun producător sau consumator nu rămâne blocat la nesfârșit.
 */
final class Depozit {

    private final int capacitate;
    private final List<Character> obiecte = new LinkedList<>();

    private final Semaphore locuriLibere;
    private final Semaphore obiecteDisponibile = new Semaphore(0, true);
    private final Semaphore mutex = new Semaphore(1, true);

    private int produse, consumate; // se modifică doar când firul deține mutex-ul

    private final Consumer<String> jurnal;
    private final Consumer<String> stare;

    /**
     * @param jurnal primește mesajele despre producere, consumare și cazurile „gol” / „plin”
     * @param stare  primește conținutul depozitului după fiecare modificare
     */
    Depozit(int capacitate, Consumer<String> jurnal, Consumer<String> stare) {
        this.capacitate = capacitate;
        this.locuriLibere = new Semaphore(capacitate, true);
        this.jurnal = jurnal;
        this.stare = stare;
    }

    // ===================== Sincronizarea producătorilor (Cornos Ilie) =====================

    /** Producătorul pune deodată F = 2 obiecte; dacă nu sunt 2 locuri libere, firul așteaptă. */
    void pune(String producator, char a, char b) throws InterruptedException {
        // tryAcquire() nu blochează: întoarce false dacă nu sunt 2 locuri libere
        if (!locuriLibere.tryAcquire(2)) {
            jurnal.accept("!!! Depozitul este PLIN - " + producator + " așteaptă 2 locuri libere");
            locuriLibere.acquire(2); // blochează firul până când consumatorii eliberează 2 locuri
        }

        mutex.acquire(); // intrare în secțiunea critică: acces exclusiv la listă
        try {
            obiecte.add(a);
            obiecte.add(b);
            produse += 2;
            jurnal.accept(producator + " a pus: " + a + ", " + b + "   | total produse: " + produse + continut());
            stare.accept(sir());
        } finally {
            mutex.release(); // ieșire din secțiunea critică
        }

        obiecteDisponibile.release(2); // anunță consumatorii: au apărut 2 obiecte
    }

    // ===================== Sincronizarea consumatorilor (Spranceana Marius) =====================

    /** Consumatorul ia câte UN obiect; dacă depozitul este gol, firul așteaptă. */
    char ia(String consumator) throws InterruptedException {
        if (!obiecteDisponibile.tryAcquire()) {
            jurnal.accept("!!! Depozitul este GOL - " + consumator + " așteaptă");
            obiecteDisponibile.acquire(); // blochează firul până când un producător pune obiecte
        }

        char obiect;
        mutex.acquire();
        try {
            obiect = obiecte.remove(0);
            consumate++;
            jurnal.accept(consumator + " a consumat: " + obiect + " | total consumate: " + consumate + continut());
            stare.accept(sir());
        } finally {
            mutex.release();
        }

        locuriLibere.release(); // anunță producătorii: s-a eliberat un loc
        return obiect;
    }

    // ===================== Afișare =====================

    String rezumat() {
        mutex.acquireUninterruptibly();
        try {
            return "total produse: " + produse + ", total consumate: " + consumate
                    + ", rămase în depozit: " + obiecte.size();
        } finally {
            mutex.release();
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
