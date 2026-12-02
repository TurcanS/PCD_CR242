import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class Depozit {
    private final List<Integer> stoc = new ArrayList<>();
    private final int capacitate;
    private final int totalNecesar;
    private final Consumer<String> output;
    private int produse = 0;
    private int consumate = 0;

    public Depozit(int capacitate, int totalNecesar, Consumer<String> output) {
        this.capacitate = capacitate;
        this.totalNecesar = totalNecesar;
        this.output = output;
    }

    // Partea lui Bogdan
    public synchronized int ia(String nume, int nrCurent, int necesar) throws InterruptedException {
        if (stoc.isEmpty()) {
            output.accept(nume + " asteapta: depozitul este gol\n");
        }
        while (stoc.isEmpty()) {
            wait();
        }
        int numar = stoc.remove(stoc.size() - 1);
        consumate++;
        output.accept(String.format("%s a luat %d (%d/%d) | %s%n",
                nume, numar, nrCurent, necesar, stare()));
        if (stoc.isEmpty()) output.accept("  >> Depozitul este gol\n");
        notifyAll();
        return numar;
    }

    // Partea lui Andrei
    public synchronized int pune(String nume, int a, int b) throws InterruptedException {
        if (produse < totalNecesar && stoc.size() == capacitate) {
            output.accept(nume + " asteapta: depozitul este plin\n");
        }
        while (produse < totalNecesar && stoc.size() == capacitate) {
            wait();
        }
        if (produse >= totalNecesar) {
            notifyAll();
            return 0;
        }
        stoc.add(a);
        produse++;
        int puse = 1;
        if (stoc.size() < capacitate) {
            stoc.add(b);
            produse++;
            puse = 2;
            output.accept(String.format("%s a pus %d si %d | %s%n", nume, a, b, stare()));
        } else {
            output.accept(String.format("%s a pus %d; %d s-a pierdut (era un singur loc liber) | %s%n",
                    nume, a, b, stare()));
        }
        if (stoc.size() == capacitate) output.accept("  >> Depozitul este plin\n");
        notifyAll();
        return puse;
    }

    public synchronized void scrie(String text) {
        output.accept(text);
    }

    public synchronized int dimensiune() {
        return stoc.size();
    }

    public synchronized int getProduse() {
        return produse;
    }

    public synchronized int getConsumate() {
        return consumate;
    }

    private String stare() {
        return "depozit " + stoc.size() + "/" + capacitate + " -> " + stoc;
    }
}
