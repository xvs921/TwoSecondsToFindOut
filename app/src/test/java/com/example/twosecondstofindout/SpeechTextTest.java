package com.example.twosecondstofindout;

import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class SpeechTextTest {

    @Test
    public void nameWithNumberIsNotMinus() {
        assertEquals("Ki volt az első magyar Forma egyes versenyző?", SpeechText.of("Ki volt az első magyar Forma–1-es versenyző?"));
        assertEquals("Hol rendezik a Forma egy Magyar Nagydíjat?", SpeechText.of("Hol rendezik a Forma–1 Magyar Nagydíjat?"));
        assertEquals("Hány pontot kap a futamgyőztes a Forma egyben?", SpeechText.of("Hány pontot kap a futamgyőztes a Forma–1-ben?"));
        assertEquals("Melyik évben lőtték fel a Szputnyik egyet?", SpeechText.of("Melyik évben lőtték fel a Szputnyik–1-et?"));
    }

    @Test
    public void arithmetic() {
        assertEquals("Mennyi hétszer nyolc?", SpeechText.of("Mennyi 7 x 8?"));
        assertEquals("Mennyi tizenkétszer kettő?", SpeechText.of("Mennyi 12 x 2?"));
        assertEquals("Mennyi tizenötször tizenöt?", SpeechText.of("Mennyi 15 x 15?"));
        assertEquals("Mennyi tízszer tíz?", SpeechText.of("Mennyi 10 x 10?"));
        assertEquals("Mennyi 12 meg 15?", SpeechText.of("Mennyi 12 + 15?"));
        assertEquals("Mennyi 100 mínusz 37?", SpeechText.of("Mennyi 100 - 37?"));
    }

    @Test
    public void scoresAndVerses() {
        assertEquals("Melyik évben győzött hat háromra Anglia ellen?", SpeechText.of("Melyik évben győzött 6:3-ra Anglia ellen?"));
        assertEquals("a BL-döntőt nulla háromról fordítva", SpeechText.of("a BL-döntőt 0:3-ról fordítva").replace("bé-el", "BL"));
        assertEquals("a negyven negyvenes állásra", SpeechText.of("a 40:40-es állásra"));
        assertEquals("a Jelenések huszonegy négy szerint", SpeechText.of("a Jelenések 21:4 szerint"));
    }

    @Test
    public void dashes() {
        assertEquals("az erdélyi sereget 1848 és 49-ben", SpeechText.of("az erdélyi sereget 1848–49-ben"));
        assertEquals("a magyar-angol visszavágón", SpeechText.of("a magyar–angol visszavágón"));
        assertEquals("Osztrák-Magyar Monarchia", SpeechText.of("Osztrák–Magyar Monarchia"));
    }

    @Test
    public void romanAndArabicOrdinals() {
        assertEquals("Melyik csatában halt meg második Lajos király?", SpeechText.of("Melyik csatában halt meg II. Lajos király?"));
        assertEquals("a tizenkilencedik században", SpeechText.of("a XIX. században"));
        assertEquals("tizennegyedik Lajos", SpeechText.of("XIV. Lajos"));
        assertEquals("az Örömódát tartalmazó kilencedik szimfóniát", SpeechText.of("az Örömódát tartalmazó IX. szimfóniát"));
        assertEquals("első Károly királyt", SpeechText.of("I. Károly királyt"));
        assertEquals("nyolcadik Henriknek", SpeechText.of("VIII. Henriknek"));
        assertEquals("a tizenhatodik században", SpeechText.of("a 16. században"));
        assertEquals("a második magyar hadsereg", SpeechText.of("a 2. magyar hadsereg"));
        assertEquals("a Jelenések huszadik fejezete", SpeechText.of("a Jelenések 20. fejezete"));
        assertEquals("az első Korinthus 13 szerint", SpeechText.of("az 1Korinthus 13 szerint"));
    }

    @Test
    public void dates() {
        assertEquals("Mit tűzünk a ruhánkra március tizenötödikén?", SpeechText.of("Mit tűzünk a ruhánkra március 15-én?"));
        assertEquals("Mit ünneplünk november elsején?", SpeechText.of("Mit ünneplünk november 1-jén?"));
        assertEquals("Aradon 1849 október hatodikán", SpeechText.of("Aradon 1849. október 6-án"));
        assertEquals("1956 október huszonharmadikán", SpeechText.of("1956. október 23-án"));
    }

    @Test
    public void abbreviations() {
        assertEquals("Körülbelül hány kilométer másodpercenként a fény sebessége?", SpeechText.of("Kb. hány km/s a fény sebessége?"));
        assertEquals("Krisztus előtt 44-ben", SpeechText.of("Kr. e. 44-ben"));
        assertEquals("Krisztus után 64-ben", SpeechText.of("Kr. u. 64-ben"));
        assertEquals("Mi a hőmérséklet es-í-mértékegysége?", SpeechText.of("Mi a hőmérséklet SI-mértékegysége?"));
        assertEquals("a 2016-os ebén", SpeechText.of("a 2016-os Eb-n"));
        assertEquals("labdarúgó-vébé-döntőt", SpeechText.of("labdarúgó-vb-döntőt"));
        assertEquals("Mennyi a semleges oldat pé-hája?", SpeechText.of("Mennyi a semleges oldat pH-ja?"));
        assertEquals("az é-úba", SpeechText.of("az EU-ba"));
        assertEquals("SIM", SpeechText.of("SIM"));
    }

    @Test
    public void foreignNamesAsTheySound() {
        assertEquals("Hány olimpiai aranyérmet nyert Májkl Felpsz?", SpeechText.of("Hány olimpiai aranyérmet nyert Michael Phelps?"));
        assertEquals("Hány Celziusz-fokon fagy meg a víz?", SpeechText.of("Hány Celsius-fokon fagy meg a víz?"));
        assertEquals("Melyik évben támadták meg a Nyújorki ikertornyokat?", SpeechText.of("Melyik évben támadták meg a New York-i ikertornyokat?"));
        assertEquals("Ki alapította az Eppölt Sztív Vozniákkal?", SpeechText.of("Ki alapította az Apple-t Steve Wozniakkal?"));
        assertEquals("Ki mászta meg elsőként a Maunt Everesztet?", SpeechText.of("Ki mászta meg elsőként a Mount Everestet?"));
        assertEquals("Hány csapat játszik a Prémier Lígben?", SpeechText.of("Hány csapat játszik a Premier League-ben?"));
        assertEquals("Mit jelent a Forma egyben a pól pozísön?", SpeechText.of("Mit jelent a Forma–1-ben a pole position?"));
        assertEquals("Mit jelent a Messiás szó?", SpeechText.of("Mit jelent a Messiás szó?"));
    }

    @Test
    public void numberWords() {
        assertEquals("ezerkilencszázötvenhat", SpeechText.cardinal(1956));
        assertEquals("kétezer-tizenhat", SpeechText.cardinal(2016));
        assertEquals("kettes", SpeechText.join("kettő", "es"));
        assertEquals("néggyel", SpeechText.join("négy", "gyel"));
        assertEquals("századik", SpeechText.ordinal(100));
        assertEquals("ezredik", SpeechText.ordinal(1000));
        assertEquals("huszonkettedik", SpeechText.ordinal(22));
        assertEquals(-1, SpeechText.roman("IIII"));
    }

    // no question of the file is left with a sign or an abbreviation the engines misread
    @Test
    public void everyQuestionOfTheFileIsReadable() throws IOException {
        Pattern misread = Pattern.compile("[–—×]|\\d ?[x:] ?\\d|\\b[IVX]+\\. |\\d\\. \\p{Ll}|Kr\\. |[Kk]b\\. |km/s|\\d\\p{Lu}");
        List<String> wrong = new ArrayList<>();
        for (String line : Files.readAllLines(Paths.get("src/main/res/raw/questions.txt"), StandardCharsets.UTF_8)) {
            String[] parts = line.split("\t");
            if (parts.length == 3 && misread.matcher(SpeechText.of(parts[1])).find()) {
                wrong.add(SpeechText.of(parts[1]));
            }
        }
        assertTrue(String.join("\n", wrong), wrong.isEmpty());
    }
}
