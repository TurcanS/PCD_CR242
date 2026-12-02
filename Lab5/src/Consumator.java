import java.util.Random;

// Partea lui Bogdan
public class Consumator implements Runnable {
    private final String nume;
    private final Depozit depozit;
    private final int necesar;
    private final Random random;
    private volatile int primite = 0;

    public Consumator(String nume, Depozit depozit, int necesar, long seed) {
        this.nume = nume;
        this.depozit = depozit;
        this.necesar = necesar;
        this.random = new Random(seed);
    }

    @Override
    public void run() {
        String eticheta = nume + " [" + Thread.currentThread().getName() + "]";
        try {
            while (primite < necesar) {
                depozit.ia(eticheta, primite + 1, necesar);
                primite++;
                Thread.sleep(50 + random.nextInt(151));
            }
            depozit.scrie(eticheta + " este indestulat cu " + necesar + " numere.\n");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public String getNume() {
        return nume;
    }

    public int getPrimite() {
        return primite;
    }
}
