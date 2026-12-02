import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import javax.swing.*;

// Partea lui Andrei
public class Main {
    static final int X = 2;
    static final int Y = 4;
    static final int Z = 4;
    static final int D = 7;
    static final int F = 2;

    public static void main(String[] args) throws Exception {
        boolean consola = Arrays.asList(args).contains("--console");
        JTextArea jurnal = consola || GraphicsEnvironment.isHeadless() ? null : deschideFereastra();
        Consumer<String> output = text -> {
            System.out.print(text);
            if (jurnal != null) SwingUtilities.invokeLater(() -> jurnal.append(text));
        };

        output.accept("LAB 5 | VARIANTA 6 | CR-242\nAndrei Toma + Ganenco Bogdan\n");
        output.accept("X=" + X + " producatori, Y=" + Y + " consumatori, Z=" + Z
                + ", D=" + D + ", F=" + F + ", obiecte: numere impare\n");
        output.accept("Pool fix: Executors.newFixedThreadPool(" + (X + Y) + "), sincronizare: Semaphore + ReentrantLock\n");
        output.accept("Total necesar: " + Y + " x " + Z + " = " + (Y * Z) + " numere\n\n");

        Depozit depozit = new Depozit(D, output);
        AtomicInteger perechiRamase = new AtomicInteger(Y * Z / F);

        Producator[] producatori = new Producator[X];
        for (int i = 0; i < X; i++) {
            producatori[i] = new Producator("Producator " + (i + 1), depozit, perechiRamase, 60 + i);
        }
        Consumator[] consumatori = new Consumator[Y];
        for (int i = 0; i < Y; i++) {
            consumatori[i] = new Consumator("Consumator " + (i + 1), depozit, Z, 600 + i);
        }

        long start = System.currentTimeMillis();
        ExecutorService pool = Executors.newFixedThreadPool(X + Y);
        for (Producator p : producatori) pool.execute(p);
        for (Consumator c : consumatori) pool.execute(c);
        pool.shutdown();
        if (!pool.awaitTermination(60, TimeUnit.SECONDS)) {
            output.accept("Timp depasit, se opreste pool-ul fortat\n");
            pool.shutdownNow();
        }
        long durata = System.currentTimeMillis() - start;

        output.accept("\n--- Rezumat ---\n");
        for (Producator p : producatori) output.accept(p.getNume() + ": a pus " + p.getPuse() + "\n");
        for (Consumator c : consumatori) output.accept(c.getNume() + ": a primit " + c.getPrimite() + "\n");
        output.accept("FINAL: " + depozit.rezumat() + ", timp=" + durata + " ms\n");
    }

    private static JTextArea deschideFereastra() throws Exception {
        JTextArea jurnal = new JTextArea();
        SwingUtilities.invokeAndWait(() -> {
            JFrame cadru = new JFrame("Lab 5 - Varianta 6 - Andrei Toma / Ganenco Bogdan");
            jurnal.setEditable(false);
            jurnal.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 14));
            cadru.add(new JScrollPane(jurnal));
            cadru.setSize(1000, 700);
            cadru.setLocationRelativeTo(null);
            cadru.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            cadru.setVisible(true);
        });
        return jurnal;
    }
}
