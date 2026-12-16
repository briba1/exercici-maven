package edu.llibreries.text;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

public class FormatadorTextTest {

    @Test
    void titolPosaMajusculaACadaParaula() {
        FormatadorText f = new FormatadorText(70);
        assertEquals("Hola Món Des De Java", f.titol("hola MÓN des de java"));
    }

    @Test
    void capLiniaSuperaLAmpleIndicat() {
        FormatadorText f = new FormatadorText(10);
        List<String> linies = f.parteixEnLinies("una frase prou llarga per haver de partir-la");
        for (String linia : linies) {
            assertTrue(linia.length() <= 10, "Línia massa llarga: " + linia);
        }
    }
}