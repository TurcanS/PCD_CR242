import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Semaphore;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Consumer;

public class Depozit {
    private final List<Integer> stoc = new ArrayList<>();
    private final int capacitate;
    private final Consumer<String> output;
    private final Semaphore locuriLibere;
    private final Semaphore numereDisponibile = new Semaphore(0, true);
    private final ReentrantLock lacat = new ReentrantLock(true);
    private int produse = 0;
    private int consumate = 0;

    public Depozit(int capacitate, Consumer<String> output) {
        this.capacitate = capacitate;
        this.output = output;
        this.locuriLibere = new Semaphore(capacitate, true);
    }

    // Partea lui Bogdan
    public int ia(String nume, int nrCurent, int necesar) throws InterruptedException {
        if (!numereDisponibile.tryAcquire()) {
            scrie(nume + " asteapta: depozitul este gol\n");
            numereDisponibile.acquire();
        }
        int numar;
        lacat.lock();
        try {
            numar = stoc.remove(0);
            consumate++;
            output.accept(String.format("%s a luat %d (%d/%d) | %s%n", nume, numar, nrCurent, necesar, stare()));
            if (stoc.isEmpty()) output.accept("  >> Depozitul este gol\n");
        } finally {
            lacat.unlock();
        }
        locuriLibere.release();
        return numar;
    }

    // Partea lui Andrei
    public void pune(String nume, int a, int b) throws InterruptedException {
        if (!locuriLibere.tryAcquire(2)) {
            scrie(nume + " asteapta: depozitul este plin\n");
            locuriLibere.acquire(2);
        }
        lacat.lock();
        try {
            stoc.add(a);
            stoc.add(b);
            produse += 2;
            output.accept(String.format("%s a pus %d si %d | %s%n", nume, a, b, stare()));
            if (stoc.size() == capacitate) output.accept("  >> Depozitul este plin\n");
        } finally {
            lacat.unlock();
        }
        numereDisponibile.release(2);
    }

    public void scrie(String text) {
        lacat.lock();
        try {
            output.accept(text);
        } finally {
            lacat.unlock();
        }
    }

    public String rezumat() {
        lacat.lock();
        try {
            return "produse=" + produse + ", consumate=" + consumate + ", ramase in depozit=" + stoc.size();
        } finally {
            lacat.unlock();
        }
    }

    private String stare() {
        return "depozit " + stoc.size() + "/" + capacitate + " -> " + stoc;
    }
}
