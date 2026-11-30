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
    area.setFont(new Font("Hack Nerd Font Mono", Font.PLAIN, 16));
    JFrame frame = new JFrame("LAB 4 GRUP 1");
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

    ExecutorService pool = Executors.newFixedThreadPool(Main.Y);

    for (int i = 0; i <= Main.Y; i++) {
      pool.execute(new Consumator(depozit, "Consumator-" + i));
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
  BlockingQueue<Integer> queue = new LinkedBlockingQueue<>(Main.D);

  public int get() throws InterruptedException {
    return queue.take();
  }
}

class Producator implements Runnable {
  Depozit dep;

  public Producator(Depozit dep, String name) {
    this.dep = dep;
  }

  @Override
  public void run() {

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
      System.out.println(name + " este îndestulat");
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }
}
