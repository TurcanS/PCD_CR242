import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;

// Partea lui Andrei
public class Producator implements Runnable {
    private final String nume;
    private final Depozit depozit;
    private final AtomicInteger perechiRamase;
    private final Random random;
    private int puse = 0;

    public Producator(String nume, Depozit depozit, AtomicInteger perechiRamase, long seed) {
        this.nume = nume;
        this.depozit = depozit;
        this.perechiRamase = perechiRamase;
        this.random = new Random(seed);
    }

    @Override
    public void run() {
        String eticheta = nume + " [" + Thread.currentThread().getName() + "]";
        try {
            while (perechiRamase.getAndDecrement() > 0) {
                int a = 2 * random.nextInt(50) + 1;
                int b = 2 * random.nextInt(50) + 1;
                depozit.pune(eticheta, a, b);
                puse += 2;
                Thread.sleep(random.nextInt(101));
            }
            depozit.scrie(eticheta + " s-a oprit: productia necesara este gata.\n");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public String getNume() {
        return nume;
    }

    public int getPuse() {
        return puse;
    }
}
