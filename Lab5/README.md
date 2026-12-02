# Laboratorul 5 - Varianta 6

Andrei Toma (producatorii) si Ganenco Bogdan (consumatorii), CR-242.

| X | Y | Z | D | F | Obiecte |
|---|---|---|---|---|---|
| 2 | 4 | 4 | 7 | 2 | numere impare |

## Pornire după integrarea consumatorilor

Acest prim commit conține partea lui Andrei. Pentru a rula aplicația completă,
trebuie adăugate clasa `Consumator` și metoda `ia()` din contribuția lui Bogdan.

```text
javac -encoding UTF-8 -d Lab5/out Lab5/src/*.java
java -cp Lab5/out Main
```

In IntelliJ: ruleaza `Main.main()`.

## Cine ce a facut

- `Producator.java`, `Main.java`, metoda `pune()` din `Depozit`: Andrei.
- `Consumator.java`, metoda `ia()` din `Depozit`: Bogdan.

## Pool de fire

Producatorii si consumatorii sunt sarcini `Runnable`, executate de
`Executors.newFixedThreadPool(6)` (X + Y fire). Dupa `execute()` se apeleaza
`shutdown()` si `awaitTermination()`.

## Sincronizare

Fara `synchronized`, `wait()`, `notify()`. Depozitul este un `ArrayList` simplu.

- `locuriLibere` (Semaphore, D permise): producatorul ia 2, consumatorul elibereaza 1.
- `numereDisponibile` (Semaphore, 0 permise): consumatorul ia 1, producatorul elibereaza 2.
- `lacat` (ReentrantLock): un singur fir modifica lista la un moment dat.
- `perechiRamase` (AtomicInteger, Y*Z/F = 8): producatorii se opresc dupa 8 perechi.

Final asteptat: `produse=16, consumate=16, ramase in depozit=0`.
