package agh.po.symulator;

import org.junit.Test;
import static org.junit.Assert.*;

public class SilnikTest {

    private Silnik silnik = new Silnik("1.6", 150, 5000, 1500);

    @Test
    public void testUruchomienieIZatrzymanie() {
        silnik.uruchom();
        assertEquals(800, silnik.getObroty());

        silnik.zatrzymaj();
        assertEquals(0, silnik.getObroty());
    }

    @Test
    public void testZmianaObrotow() {
        silnik.uruchom();

        silnik.zwiekszObroty();
        assertEquals(1300, silnik.getObroty());

        silnik.zmniejszObroty();
        assertEquals(800, silnik.getObroty());
    }

    @Test
    public void testZakresObrotow() {
        silnik.uruchom();

        silnik.zwiekszObroty();
        silnik.zwiekszObroty();
        assertEquals(1500, silnik.getObroty());

        silnik.zmniejszObroty();
        silnik.zmniejszObroty();
        silnik.zmniejszObroty();
        assertEquals(800, silnik.getObroty());
    }
}