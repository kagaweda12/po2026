package agh.po.symulator;
import java.util.List;
import java.util.ArrayList;
import java.util.concurrent.CopyOnWriteArrayList;

public class Samochod extends Thread {
    private boolean stanWlaczenia;
    private String nrRejest;
    private String model;
    private double predkoscMax;
    private Silnik silnik;
    private Skrzynia_biegow skrzynia;
    private Pozycja aktualnaPozycja;
    private final List<SamochodListener> listeners =
            new CopyOnWriteArrayList<>(); // nie chcemy miec dostepu z roznych watkow, dlatego zmieniamy na tylko ArrayList
    private volatile Pozycja cel;

    public Samochod(String nrRejest, String model, double predkoscMax, Silnik silnik, Skrzynia_biegow skrzynia, Pozycja aktualnaPozycja) {
        this.nrRejest = nrRejest;
        this.model = model;
        this.predkoscMax = predkoscMax;
        this.silnik = silnik;
        this.skrzynia = skrzynia;
        this.aktualnaPozycja = aktualnaPozycja;
        this.stanWlaczenia = false;
        setDaemon(true); // // wątek tła: nie zatrzymuje programu przy zamknięciu okay
        start(); // uruchamia metode run()
    }

    public void jedzDo(Pozycja nowyCel) {
        this.cel = nowyCel;
    }
    @Override
    public void run() {
        double dt = 0.1;

        while (true) {
            Pozycja docelowa = cel;

            if (docelowa != null
                    && !getAktPozycja().rowna(docelowa)
                    && getAktPredkosc() > 0) {

                getAktPozycja().przemiesc(
                        dt, getAktPredkosc(), docelowa);

                notifyListeners();
            }

            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    public void wlacz() {
        this.stanWlaczenia = true;
        silnik.uruchom();
        System.out.println("Samochód " + model + " (" + nrRejest + ") został włączony.");
        notifyListeners();

    }

    public void wylacz() {
        this.stanWlaczenia = false;
        silnik.zatrzymaj();
        skrzynia.wyzerujBieg();
        System.out.println("Samochód " + model + "został wyłączony.");
        notifyListeners();
    }

    public double getWaga() {
        return silnik.getWaga() + skrzynia.getWaga() + skrzynia.getSprzeglo().getWaga();
    }

    public double getAktPredkosc() {
        if (!stanWlaczenia || skrzynia.getAktualnyBieg() == 0) {
            return 0.0;
        }
        double wyliczonaPredk = (silnik.getObroty() / 100.0) * skrzynia.getAktPrzelozenie();
        return Math.min(wyliczonaPredk, predkoscMax);
    }
    public void zwiekszObroty() {
        getSilnik().zwiekszObroty();
        notifyListeners();
    }

    public void zmniejszObroty() {
        getSilnik().zmniejszObroty();
        notifyListeners();
    }

    public void zwiekszBieg() throws Exception {
        getSkrzynia().zwiekszBieg();
        notifyListeners();
    }

    public void zmniejszBieg() throws Exception {
        getSkrzynia().zmniejszBieg(); // w klasie skrzynia biegow jest wyjatek - podczas próby zmiany biegu bez wcisnietego sprzegla
        notifyListeners();
    }

    public void wcisnijSprzeglo() {
        getSkrzynia().getSprzeglo().wcisnij();
        notifyListeners();
    }

    public void zwolnijSprzeglo() {
        getSkrzynia().getSprzeglo().zwolnij();
        notifyListeners();
    }
    public Pozycja getAktPozycja() {
        return aktualnaPozycja;
    }

    public Silnik getSilnik() {
        return silnik;
    }

    public Skrzynia_biegow getSkrzynia() {
        return skrzynia;
    }

    public String getModel() {
        return model;
    }

    public String getNrRejest() {
        return nrRejest;
    }

    public boolean isStanWlaczenia() {
        return stanWlaczenia;
    }

    public void addListener(SamochodListener l) {
        listeners.add(l);
    }

    public void removeListener(SamochodListener l) {
        listeners.remove(l);
    }

    private void notifyListeners() {
        for (SamochodListener l : listeners) {
            l.update();
        }
    }

    @Override
    public String toString() {
        return model + " - " + nrRejest;
    }
}
