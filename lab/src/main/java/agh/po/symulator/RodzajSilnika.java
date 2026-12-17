package agh.po.symulator;

public enum RodzajSilnika {

    BENZYNOWY("Benzynowy 1.6", 120, 6000, 6500),
    DIESEL("Diesel 2.0 TDI", 165, 9500, 4500);

    private final String nazwa;
    private final int waga;
    private final double cena;
    private final int maxObroty;

    RodzajSilnika(String nazwa, int waga, double cena, int maxObroty) {
        this.nazwa = nazwa;
        this.waga = waga;
        this.cena = cena;
        this.maxObroty = maxObroty;
    }

    public Silnik utworz() {
        return new Silnik(nazwa, waga, cena, maxObroty);
    }

    @Override
    public String toString() {
        return nazwa;
    }
}