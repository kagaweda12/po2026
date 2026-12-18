package agh.po.symulator;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class SkrzyniaBiegowTest {

    private final Skrzynia_biegow skrzynia =
            new Skrzynia_biegow("Manual", 50, 2000);

    @Test
    public void testZmianaBiegu() throws Exception {
        skrzynia.getSprzeglo().wcisnij();

        assertEquals(0, skrzynia.getAktualnyBieg());

        skrzynia.zwiekszBieg();
        assertEquals(1, skrzynia.getAktualnyBieg());

        skrzynia.zmniejszBieg();
        assertEquals(0, skrzynia.getAktualnyBieg());
    }

    @Test
    public void testZakresBiegow() throws Exception { // u mnie 0-5
        skrzynia.getSprzeglo().wcisnij();

        for (int i = 0; i < 6; i++) {
            skrzynia.zwiekszBieg();
        }

        assertEquals(5, skrzynia.getAktualnyBieg());

        for (int i = 0; i < 6; i++) {
            skrzynia.zmniejszBieg();
        }

        assertEquals(0, skrzynia.getAktualnyBieg());
    }

    @Test(expected = Exception.class)
    public void testZwiekszBezSprzegla() throws Exception {
        skrzynia.getSprzeglo().zwolnij();
        skrzynia.zwiekszBieg();
    }

    @Test(expected = Exception.class)
    public void testZmniejszBezSprzegla() throws Exception {
        skrzynia.getSprzeglo().zwolnij();
        skrzynia.zmniejszBieg();
    }
}