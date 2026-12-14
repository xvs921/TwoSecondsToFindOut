package com.example.twosecondstofindout;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

// An update from the 1.0.1 of the store. upgrade/vagdra-1.0.1.db was made by the code of 1.0.1 (version 15),
// as if it was played: the team Pirosak (Anna, Cili) and Béla, a finished game of 3 answers,
// the own question "Saját kérdés: hány lába van a póknak?" and the flagged "Melyik a legkisebb óceán?".
@RunWith(RobolectricTestRunner.class)
public class UpgradeFromReleaseTest {

    private Context context;
    private Database database;

    @Before
    public void setUp() throws Exception {
        context = RuntimeEnvironment.getApplication();
        File file = context.getDatabasePath(Database.DATABASE_NAME);
        file.getParentFile().mkdirs();
        try (InputStream release = getClass().getClassLoader().getResourceAsStream("upgrade/vagdra-1.0.1.db")) {
            Files.copy(release, file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
        database = new Database(context);
    }

    @After
    public void tearDown() {
        database.close();
    }

    @Test
    public void thePlayersTheStatisticsAndTheOwnQuestionsStay() {
        SQLiteDatabase db = database.getWritableDatabase();
        assertEquals(16, db.getVersion());
        assertEquals(1, database.selectTotals()[0]);
        assertEquals(3, database.selectTotals()[1]);
        assertEquals(2, database.selectTotals()[2]);
        List<Database.Player> players = database.selectPlayers();
        assertEquals("Pirosak", players.get(0).name);
        assertEquals("Anna", players.get(0).members.get(0).name);
        assertEquals("Cili", players.get(0).members.get(1).name);
        assertEquals("Béla", players.get(1).name);
        assertEquals(5000, players.get(1).answerMs);
        assertEquals("Nyolc", answerOf(db, "Saját kérdés: hány lába van a póknak?"));
    }

    // the question that was replaced keeps its flag, so it can be found among the flagged ones
    @Test
    public void theReplacedQuestionsComeWithTheirNewAnswers() {
        SQLiteDatabase db = database.getWritableDatabase();
        assertEquals("Csendes-óceán", answerOf(db, "Melyik óceánban fekszik Hawaii?"));
        assertEquals(null, answerOf(db, "Melyik a legkisebb óceán?"));
        Cursor flagged = database.selectFlaggedQuestions();
        assertEquals(1, flagged.getCount());
        flagged.moveToFirst();
        assertEquals("Melyik óceánban fekszik Hawaii?", flagged.getString(1));
        flagged.close();
    }

    // after the update the questions are the same as after a new install, with the own question
    @Test
    public void everyQuestionIsLikeInANewInstall() throws Exception {
        SQLiteDatabase db = database.getWritableDatabase();
        int count = 0;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(context.getResources().openRawResource(R.raw.questions), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String[] parts = line.split("\t");
                if (parts.length < 3) {
                    continue;
                }
                assertEquals(parts[1], parts[2], answerOf(db, parts[1]));
                count++;
            }
        }
        Cursor all = db.rawQuery("SELECT COUNT(*) FROM questions", null);
        all.moveToFirst();
        assertEquals(count + 1, all.getInt(0));
        all.close();
    }

    // the settings of 1.0.1 are kept in the same place: the Gyors játék starts a game after the update
    @Test
    public void theGameGoesOnAfterTheUpdate() {
        GameState gameState = new GameState(context);
        gameState.setHelpShown();
        gameState.start(2, false);
        gameState.setInProgress(false);
        MainActivity main = Robolectric.buildActivity(MainActivity.class).setup().get();
        main.findViewById(R.id.ButtonQuickStart).performClick();
        assertEquals(QuestionActivity.class.getName(), shadowOf(main).getNextStartedActivity().getComponent().getClassName());
        QuestionActivity game = Robolectric.buildActivity(QuestionActivity.class).setup().get();
        game.findViewById(R.id.ButtonStartStop).performClick();
        game.findViewById(R.id.ButtonOk).performClick();
        assertTrue(database.hasAnswers());
    }

    private static String answerOf(SQLiteDatabase db, String question) {
        Cursor cursor = db.rawQuery("SELECT answer FROM questions WHERE question = ?", new String[]{question});
        String answer = cursor.moveToFirst() ? cursor.getString(0) : null;
        cursor.close();
        return answer;
    }
}
