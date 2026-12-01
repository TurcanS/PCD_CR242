import javax.swing.*;
import java.awt.Font;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

public class Main {
  public static final int X = 2; // X producători
  public static final int Y = 3; // sunt consumate de Y consumator
  public static final int Z = 11; // este îndestulat cu Z obiecte
  public static final int D = 8; // Dimensiunea depozitului este D
  public static final int F = 2; // generează aleatoriu F obiecte

  public static void main(String[] args) {
    JTextArea area = new JTextArea();
    area.setEditable(false);
    area.setFont(new Font("Hack Nerd Font Mono", Font.PLAIN, 14));
    JFrame frame = new JFrame("LAB 5 GRUP 1");
    frame.add(new JScrollPane(area));
    frame.setSize(600, 1030);
    frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
    frame.setVisible(true);

    System.setOut(new PrintStream(new OutputStream() {
      public void write(int b) {
        area.append(String.valueOf((char) b));
      }
    }, true));

    // MAIN
    System.out.println("START PROGRAMUL");

    Depozit depozit = new Depozit();

    ExecutorService pool = Executors.newFixedThreadPool((Main.Y + Main.X));

    for (int i = 0; i < Main.Y; i++) {
      pool.execute(new Consumator(depozit, "Consumator-" + i));
    }

    for (int i = 0; i < Main.X; i++) {
      pool.execute(new Producator(depozit, "Producator-" + i));
    }

    pool.shutdown();
    try {
      pool.awaitTermination(1, TimeUnit.MINUTES);
    } catch (InterruptedException e) {
      pool.shutdownNow();
    }
    System.out.print("PROGRAMUL SA FINALIZAT");
  }
}

class Depozit {
  BlockingQueue<Integer> queue = new ArrayBlockingQueue<>(Main.D);

  public void put(int val1, int val2) throws InterruptedException {
        queue.put(val1);
        queue.put(val2);
  }

  public int get() throws InterruptedException {
    return queue.take();
  }
}

class Producator implements Runnable {
  Depozit dep;
  String name;
  int maxProdus = 17; //((int) ((Main.Y * Main.Z) / 2)) + 1;
  int produse = 0;
  int valoare1 = 0;
  int valoare2 = 0;

  public Producator(Depozit dep, String name) {
    this.dep = dep;
    this.name = name;
  }

  @Override
  public void run() {
    while (produse <= maxProdus) {
      valoare1 = ThreadLocalRandom.current().nextInt(50, 499) * 2;
      valoare2 = ThreadLocalRandom.current().nextInt(50, 499) * 2;
      try {
        dep.put(valoare1, valoare2);
        produse += 2;
        System.out.println("+ " + name + " a produs " + valoare1 + " si " + valoare2);
      } catch (InterruptedException e) {
        return;
      }
    }
    System.out.println("| " + name + " a terminat producerea");
  }
}

class Consumator implements Runnable {
  Depozit dep;
  String name;
  int val = 0;

  public Consumator(Depozit dep, String name) {
    this.dep = dep;
    this.name = name;
  }

  @Override
  public void run() {
    try {
      while (val < Main.Z) {
        int obj = dep.get();
        val++;
        System.out.println(name + " a consumat obiectul " + obj
            + " (" + val + "/" + Main.Z + ")");
      }
      System.out.println(name + " este indestulat");
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }
}
