package com.example.twosecondstofindout;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

// The text of a question as the phone should say it. The Hungarian text-to-speech engines
// misread signs, abbreviations and numbers: "Forma–1" is "forma mínusz egy", "7 x 8" is
// "hét iksz nyolc", "II. Lajos" is "i i Lajos". These are written out in words here, the
// question on the screen stays as it is.
public final class SpeechText
{
    private SpeechText()
    {
    }

    private static final String NOT_WORD_BEFORE = "(?<![\\p{L}\\d])";
    private static final String NOT_WORD_AFTER = "(?![\\p{L}\\d])";

    // abbreviations, and letter by letter the ones that are spelled out when spoken
    private static final String[][] WORDS = {
            {"Kr. e.", "Krisztus előtt"},
            {"Kr. u.", "Krisztus után"},
            {"Kb.", "Körülbelül"},
            {"kb.", "körülbelül"},
            {"km/s", "kilométer másodpercenként"},
            {"US Open", "jú esz ópen"},
            {"ChatGPT", "Csetdzsípítí"},
            {"mRNS", "em-er-en-es"},
            {"NSZK", "en-esz-ká"},
            {"USA", "ú-es-á"},
            {"NBA", "en-bé-á"},
            {"DNS", "dé-en-es"},
            {"GPS", "gé-pé-es"},
            {"WWW", "vé-vé-vé"},
            {"PDC", "pé-dé-cé"},
            {"SI", "es-í"},
            {"BL", "bé-el"},
            {"EU", "é-ú"},
            {"AI", "á-í"},
            {"pH", "pé-há"},
            {"Eb", "ebé"},
            {"vb", "vébé"},
    };

    // foreign names and words as they sound, because the engines read them by the Hungarian
    // rules: Michael is "micsael", Celsius is "celsiusz" with s. With the endings of the questions.
    private static final String[][] FOREIGN = {
            {"Michael Jordan", "Májkl Dzsordan"},
            {"Michael Phelps", "Májkl Felpsz"},
            {"Michael Schumacher", "Mihael Sumáher"},
            {"Lewis Hamilton", "Lújisz Hemilton"},
            {"Usain Bolt", "Juszéjn Bolt"},
            {"Kobe Bryant", "Kóbi Brájent"},
            {"Tiger Woods", "Tájger Vudz"},
            {"Freddie Mercury", "Fredi Mörkjuri"},
            {"Lionel Messi", "Lionel Messzi"},
            {"Cristiano Ronaldo", "Krisztiánó Ronaldó"},
            {"Roger Federer", "Rodzser Federer"},
            {"Max Verstappen", "Max Ferstappen"},
            {"Armand Duplantis", "Armand Duplantisz"},
            {"Shaolin", "Saolin"},
            {"Shaoang", "Saoang"},
            {"Harry Potter", "Herri Potter"},
            {"Sherlock Holmes", "Serlok Holmsz"},
            {"Robinson Crusoe", "Robinzon Kruzó"},
            {"Don Quijotét", "Don Kihótét"},
            {"Faustot", "Fausztot"},
            {"Guernicát", "Gernikát"},
            {"Mona Lisát", "Móna Lízát"},
            {"Sixtus", "Sziksztusz"},
            {"Jurassic Parkot", "Dzsurasszik Párkot"},
            {"Titanicot", "Titanikot"},
            {"Titanic", "Titanik"},
            {"James Bondot", "Dzséjmsz Bondot"},
            {"Oscar", "Oszkár"},
            {"Yesterday", "Jeszterdéj"},
            {"Mickey", "Miki"},
            {"Shrek", "Srek"},
            {"Scooby-Doo", "Szkúbi-Dú"},
            {"Jerryben", "Dzseriben"},
            {"Jerry", "Dzseri"},
            {"Garfield", "Gárfild"},
            {"Batman", "Betmen"},
            {"Hulk", "Halk"},
            {"McQueen", "Mekkvín"},
            {"Disney", "Diszni"},
            {"Simba", "Szimba"},
            {"Facebook", "Fészbuk"},
            {"iPhone", "ájfon"},
            {"Apple", "Eppöl"},
            {"Windows", "Vindóz"},
            {"Microsoftot", "Májkroszoftot"},
            {"Paul Allennel", "Pól Ellennel"},
            {"Steve Wozniakkal", "Sztív Vozniákkal"},
            {"World Wide Web", "Vörld Vájd Veb"},
            {"Wright", "Rájt"},
            {"Pearl Harbort", "Pörl Hárbort"},
            {"Watergate", "Vótergéjt"},
            {"John F. Kennedyt", "Dzson Ef Kennedit"},
            {"I have a dream", "áj hev e dríim"},
            {"New York", "Nyújork"},
            {"Golden Gate", "Góldn Géjt"},
            {"Mount Everestet", "Maunt Everesztet"},
            {"Mount Everest", "Maunt Evereszt"},
            {"Loch Ness", "Loh Nesz"},
            {"Stonehenge", "Sztónhendzs"},
            {"Machu Picchu", "Macsu Pikcsu"},
            {"Sagrada Família", "Szagrada Família"},
            {"Colosseum", "Kolosszeum"},
            {"Corcovado", "Korkovádó"},
            {"Wales", "Vélsz"},
            {"Hawaii", "Havaj"},
            {"Uruguay", "Uruguáj"},
            {"Paraguay", "Paraguáj"},
            {"Ecuador", "Ekvádor"},
            {"Jamaica", "Jamajka"},
            {"Mallorca", "Majorka"},
            {"Liechtenstein", "Lihtenstájn"},
            {"schengeni", "sengeni"},
            {"maastrichti", "másztrihti"},
            {"Lech Wałęsa", "Leh Vavensza"},
            {"Francisco Pizarro", "Fransziszkó Pizarró"},
            {"Julius Caesar", "Juliusz Cézár"},
            {"hastingsi", "hésztingszi"},
            {"Lusitania", "Luzitánia"},
            {"Amundsen", "Amundszen"},
            {"Nelson Mandela", "Nelszon Mandela"},
            {"Francis Crickkel", "Frenszisz Krikkel"},
            {"Tenzing Norgayjel", "Tenzing Norgéjjel"},
            {"Marie Curie", "Mári Küri"},
            {"Einstein", "Ajnstájn"},
            {"Newton", "Nyúton"},
            {"Fahrenheit", "Fárenhájt"},
            {"Celsius", "Celziusz"},
            {"Olympus Mons", "Olimpusz Monsz"},
            {"NASA", "Nasza"},
            {"BASIC", "Béjzik"},
            {"T-modell", "Té-modell"},
            {"Wembley", "Vemblí"},
            {"Wimbledont", "Vimbldont"},
            {"Roland Garrost", "Rolan Garroszt"},
            {"Australian Opent", "Osztréljen Ópent"},
            {"open érában", "ópen érában"},
            {"Grand Slam", "Gren Szlem"},
            {"Old Trafford", "Óld Trefford"},
            {"Santiago Bernabéu", "Szantiágó Bernabeu"},
            {"Allianz Arena", "Alliánc Aréna"},
            {"Anfield", "Enfíld"},
            {"San Siro", "Szan Sziró"},
            {"Premier League", "Prémier Líg"},
            {"Tour de France", "Túr dö Fransz"},
            {"Tour de Hongrie", "Túr dö Ongri"},
            {"Giro d’Italia", "Dzsiró ditália"},
            {"Ryder", "Rájder"},
            {"Davis", "Déjvisz"},
            {"America’s Cupot", "Amerikász Kapot"},
            {"Stanley", "Szténli"},
            {"Super Bowl", "Szupör Ból"},
            {"touchdown", "tacsdaun"},
            {"baseballcsapatból", "bézbólcsapatból"},
            {"baseballban", "bézbólban"},
            {"home runt", "hóm rant"},
            {"strike", "sztrájk"},
            {"break", "bréjk"},
            {"pool", "púl"},
            {"snookerasztalon", "sznúkerasztalon"},
            {"snookerben", "sznúkerben"},
            {"bowlingban", "bólingban"},
            {"bowlingjátszmában", "bólingjátszmában"},
            {"birdie", "bördi"},
            {"eagle", "ígl"},
            {"hole in one", "hól in van"},
            {"slam dunk", "szlem dank"},
            {"pole position", "pól pozísön"},
            {"golfmajort", "golfmédzsort"},
            {"dartsban", "dartszban"},
            {"darts", "dartsz"},
            {"rugby union", "rögbi júnion"},
            {"try", "tráj"},
            {"All Blacksnek", "Ól Bleksznek"},
            {"Azzurrinak", "Adzurrinak"},
            {"Kaiser", "Kájzer"},
    };

    private static final String MONTHS = "(január|február|március|április|május|június|július|augusztus|szeptember|október|november|december)";

    public static String of(String text)
    {
        String speech = text;
        for (String[] word : FOREIGN) {
            speech = replaceWord(speech, word[0], word[1]);
        }
        for (String[] word : WORDS) {
            speech = replaceWord(speech, word[0], word[1]);
        }
        // the books of the Bible with a number: 1Korinthus is első Korinthus
        speech = replace(speech, NOT_WORD_BEFORE + "([1-3])(?=\\p{Lu})", m -> ordinal(number(m.group(1))) + " ");
        // a name with a number: Forma–1-es is Forma egyes, Szputnyik–1-et is Szputnyik egyet
        speech = replace(speech, "(\\p{L})[–—](\\d+)(?:-(\\p{L}+))?" + NOT_WORD_AFTER,
                m -> withWords(m.group(0), m.group(1) + " ", cardinal(number(m.group(2))), m.group(3)));
        // arithmetic: 7 x 8 is hétszer nyolc, 12 + 15 is 12 meg 15, 100 - 37 is 100 mínusz 37
        speech = replace(speech, NOT_WORD_BEFORE + "(\\d+) ?[x×] ?(\\d+)" + NOT_WORD_AFTER,
                m -> times(number(m.group(1))) == null || cardinal(number(m.group(2))) == null
                        ? m.group(0) : times(number(m.group(1))) + " " + cardinal(number(m.group(2))));
        speech = speech.replaceAll("(\\d) \\+ (\\d)", "$1 meg $2");
        speech = speech.replaceAll("(\\d) [-−] (\\d)", "$1 mínusz $2");
        // a range of years: 1848–49-ben is 1848 és 49-ben
        speech = speech.replaceAll("(\\d) ?[–—] ?(\\d)", "$1 és $2");
        // a dash between words, e.g. magyar–angol, or a dash as a pause
        speech = speech.replaceAll("(\\p{L})[–—](\\p{L})", "$1-$2");
        speech = speech.replaceAll(" [–—] ", ", ");
        // a score or a Bible verse: 6:3-ra is hat háromra, 21:4 is huszonegy négy
        speech = replace(speech, NOT_WORD_BEFORE + "(\\d+):(\\d+)(?:-(\\p{L}+))?" + NOT_WORD_AFTER,
                m -> {
                    String first = cardinal(number(m.group(1)));
                    return first == null ? m.group(0) : withWords(m.group(0), first + " ", cardinal(number(m.group(2))), m.group(3));
                });
        // a date: március 15-én is március tizenötödikén. The year before it is read without the dot.
        speech = replace(speech, MONTHS + " (\\d{1,2})-(\\p{L}+)", m -> {
            String day = day(number(m.group(2)), m.group(3));
            return day == null ? m.group(0) : m.group(1) + " " + day;
        });
        speech = speech.replaceAll("(\\d{4})\\.(?= " + MONTHS + ")", "$1");
        // ordinals: II. Lajos is második Lajos, a 16. században is a tizenhatodik században
        speech = replace(speech, "(?<![\\p{L}\\d.])([IVX]+)\\.(?= \\p{L})", m -> {
            String ordinal = ordinal(roman(m.group(1)));
            return ordinal == null ? m.group(0) : ordinal;
        });
        speech = replace(speech, "(?<![\\p{L}\\d.,:])(\\d{1,3})\\.(?= \\p{Ll})", m -> {
            String ordinal = ordinal(number(m.group(1)));
            return ordinal == null ? m.group(0) : ordinal;
        });
        return speech;
    }

    private interface Replacement
    {
        String apply(Matcher match);
    }

    private static String replace(String text, String regex, Replacement replacement)
    {
        Matcher match = Pattern.compile(regex).matcher(text);
        StringBuffer result = new StringBuffer();
        while (match.find()) {
            match.appendReplacement(result, Matcher.quoteReplacement(replacement.apply(match)));
        }
        match.appendTail(result);
        return result.toString();
    }

    // the whole word, e.g. SI, SI-mértékegysége or Eb-n, but not SIM. A short ending is joined: Eb-n is ebén.
    private static String replaceWord(String text, String word, String spoken)
    {
        return replace(text, NOT_WORD_BEFORE + Pattern.quote(word) + "(?:-(\\p{L}+))?" + NOT_WORD_AFTER, m -> {
            String ending = m.group(1);
            if (ending == null) {
                return spoken;
            }
            return ending.length() <= 3 ? spoken + ending : spoken + "-" + ending;
        });
    }

    // prefix + the number in words with its ending, or the original text if the number is too big
    private static String withWords(String original, String prefix, String words, String ending)
    {
        return words == null ? original : prefix + join(words, ending);
    }

    private static int number(String digits)
    {
        return digits.length() > 5 ? -1 : Integer.parseInt(digits);
    }

    // a number in words and its ending as written after the digits: 1-es is egyes, 2-es is kettes, 4-gyel is néggyel
    static String join(String words, String ending)
    {
        if (ending == null || ending.isEmpty()) {
            return words;
        }
        if (words.endsWith("kettő") && "aáeéiíoóöőuúüű".indexOf(ending.charAt(0)) >= 0) {
            return words.substring(0, words.length() - 1) + ending;
        }
        for (String digraph : new String[]{"gy", "ny", "ty", "sz", "zs", "cs", "ly"}) {
            if (words.endsWith(digraph) && ending.startsWith(digraph)) {
                return words.substring(0, words.length() - 1) + ending;
            }
        }
        return words + ending;
    }

    private static final String[] UNITS = {"", "egy", "kettő", "három", "négy", "öt", "hat", "hét", "nyolc", "kilenc"};
    private static final String[] TENS = {"", "tíz", "húsz", "harminc", "negyven", "ötven", "hatvan", "hetven", "nyolcvan", "kilencven"};
    private static final String[] TENS_BEFORE_UNIT = {"", "tizen", "huszon", "harminc", "negyven", "ötven", "hatvan", "hetven", "nyolcvan", "kilencven"};
    private static final String[] UNIT_ORDINALS = {"", "egyedik", "kettedik", "harmadik", "negyedik", "ötödik", "hatodik", "hetedik", "nyolcadik", "kilencedik"};
    private static final String[] TEN_ORDINALS = {"", "tizedik", "huszadik", "harmincadik", "negyvenedik", "ötvenedik", "hatvanadik", "hetvenedik", "nyolcvanadik", "kilencvenedik"};
    private static final String[] UNIT_TIMES = {"", "egyszer", "kétszer", "háromszor", "négyszer", "ötször", "hatszor", "hétszer", "nyolcszor", "kilencszer"};
    private static final String[] TEN_TIMES = {"", "tízszer", "húszszor", "harmincszor", "negyvenszer", "ötvenszer", "hatvanszor", "hetvenszer", "nyolcvanszor", "kilencvenszer"};

    // the part before the last tens and units, e.g. ezerkilencszáz for 1956
    private static String hundredsAndThousands(int number)
    {
        int thousands = number / 1000;
        int hundreds = number / 100 % 10;
        StringBuilder words = new StringBuilder();
        if (thousands > 0) {
            words.append(thousands == 1 ? "" : multiplier(thousands)).append("ezer");
            if (thousands > 1 && number % 1000 > 0) {
                words.append("-");
            }
        }
        if (hundreds > 0) {
            words.append(hundreds == 1 ? "" : multiplier(hundreds)).append("száz");
        }
        return words.toString();
    }

    private static String multiplier(int unit)
    {
        return unit == 2 ? "két" : UNITS[unit];
    }

    // 0-9999 in words, null if bigger
    static String cardinal(int number)
    {
        if (number < 0 || number > 9999) {
            return null;
        }
        if (number == 0) {
            return "nulla";
        }
        int tens = number / 10 % 10;
        int units = number % 10;
        String last = units == 0 ? TENS[tens] : TENS_BEFORE_UNIT[tens] + UNITS[units];
        return hundredsAndThousands(number) + last;
    }

    // 1-9999 as an ordinal (első, második, tizenhatodik), null if not
    static String ordinal(int number)
    {
        if (number < 1 || number > 9999) {
            return null;
        }
        if (number == 1) {
            return "első";
        }
        if (number == 2) {
            return "második";
        }
        int tens = number / 10 % 10;
        int units = number % 10;
        String before = hundredsAndThousands(number);
        if (units > 0) {
            return before + TENS_BEFORE_UNIT[tens] + UNIT_ORDINALS[units];
        }
        if (tens > 0) {
            return before + TEN_ORDINALS[tens];
        }
        if (number % 1000 == 0) {
            return before.substring(0, before.length() - "ezer".length()) + "ezredik";
        }
        return before + "adik";
    }

    // how many times: 7 is hétszer, 12 is tizenkétszer, null if not 1-9999
    static String times(int number)
    {
        if (number < 1 || number > 9999) {
            return null;
        }
        int tens = number / 10 % 10;
        int units = number % 10;
        String before = hundredsAndThousands(number);
        if (units > 0) {
            return before + TENS_BEFORE_UNIT[tens] + UNIT_TIMES[units];
        }
        if (tens > 0) {
            return before + TEN_TIMES[tens];
        }
        return before + (number % 1000 == 0 ? "szer" : "szor");
    }

    // a day with its ending as written after the digits: 6-án is hatodikán, 1-jén is elsején, null if unknown
    static String day(int number, String ending)
    {
        if (number < 1 || number > 31 || "aáeéj".indexOf(ending.charAt(0)) < 0) {
            return null;
        }
        String vowelEnding = ending.startsWith("j") ? ending.substring(1) : ending;
        if (vowelEnding.isEmpty()) {
            return null;
        }
        return (number == 1 ? "elsej" : ordinal(number)) + vowelEnding;
    }

    // I-XXXIX, -1 if not a Roman number
    static int roman(String letters)
    {
        int value = 0;
        int i = 0;
        while (i < letters.length() && letters.charAt(i) == 'X') {
            value += 10;
            i++;
        }
        String rest = letters.substring(i);
        String[] units = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX"};
        for (int unit = 0; unit < units.length; unit++) {
            if (units[unit].equals(rest)) {
                return i > 3 || value + unit == 0 ? -1 : value + unit;
            }
        }
        return -1;
    }
}
