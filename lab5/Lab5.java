import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import javax.swing.*;

public class Lab5 {


    public static void main(String[] args) {
        JTextArea area = new JTextArea();
        area.setEditable(false);
        JFrame frame = new JFrame("Lab5");
        frame.add(new JScrollPane(area));
        frame.setSize(700, 400);
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setVisible(true);

        System.setOut(new PrintStream(new OutputStream() {
            public void write(int b) {
                area.append(String.valueOf((char) b));
        }
        }, true));

        Depozit depozit = new Depozit();

        ExecutorService executor = Executors.newFixedThreadPool(7);

        for(int i = 0; i < 3; i++ ){
            executor.execute(new Consumator(depozit));
        }

        for(int i = 0; i < 4; i++ ){
            executor.execute(new Producator(depozit));
        }

        executor.shutdown();

        try {
            executor.awaitTermination(1, TimeUnit.MINUTES);
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
    }


}

class Depozit {

    private static final BlockingQueue<Character> queue = new ArrayBlockingQueue<>(10);

    public void alimentare(Character c1, Character c2) throws InterruptedException {
        queue.put(c1);

        if(queue.offer(c2)){
            System.out.println("Producatorul " + Thread.currentThread().getName() + " a depus " + c1 + " , " + c2 + " in depozit");
        } else {
            System.out.println("Producatorul " + Thread.currentThread().getName() + " a depus doar " + c1 + " in depozit");
        }


    }

    public Character vinzare() throws InterruptedException {
        return queue.take();
    }
   
}

class Producator implements Runnable{
    private Depozit depozit;
    private int items = 0;
    private List<Character> consoane = List.of('b', 'c', 'd', 'f', 'g', 'h', 'j', 'k', 'l', 'm', 'n',
      'p', 'q', 'r', 's', 't', 'v', 'w', 'x', 'y', 'z');
    

    Producator(Depozit dep){
        this.depozit = dep;
    }

    @Override
    public void run(){
        while(items < 3){
            Character c1 = consoane.get(ThreadLocalRandom.current().nextInt(consoane.size()));
            Character c2 = consoane.get(ThreadLocalRandom.current().nextInt(consoane.size()));
            try {
                depozit.alimentare(c1, c2);
                items++;

                Thread.sleep(100);
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
        }
    }
}

class Consumator implements Runnable{
    Depozit depozit;
    private int counter = 0;

    Consumator(Depozit dep){
        this.depozit = dep;
    }

    @Override 
    public void run(){
        while(counter < 3) {
            try {
                System.out.println("Consumatorul " + Thread.currentThread().getName() + " a consumat " + depozit.vinzare());
                counter++;
                Thread.sleep(100);
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
        }

    }

}