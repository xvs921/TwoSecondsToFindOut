package com.example.twosecondstofindout;

import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.TextView;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import static org.junit.Assert.assertEquals;
import static org.robolectric.Shadows.shadowOf;

// The main menu with a fresh database, the help was already shown
@RunWith(RobolectricTestRunner.class)
public class MainScreenTest {

    private Context context;
    private Database database;
    private GameState gameState;

    @Before
    public void setUp() {
        context = RuntimeEnvironment.getApplication();
        database = new Database(context);
        gameState = new GameState(context);
        gameState.setHelpShown();
        database.insertPlayersForNewGame(new String[]{"Anna", "Béla", "Cili"}, new int[]{1, 2, 3});
    }

    @After
    public void tearDown() {
        database.close();
    }

    @Test
    public void theQuickStartIsHiddenBeforeTheFirstGame() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        assertEquals(View.GONE, activity.findViewById(R.id.ButtonQuickStart).getVisibility());
    }

    @Test
    public void theQuickStartSaysWhoPlaysAndHowLong() {
        gameState.start(3, false);
        gameState.setInProgress(false);
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        assertEquals(View.VISIBLE, activity.findViewById(R.id.ButtonQuickStart).getVisibility());
        // under the title, inside the button: it belongs to the Gyors játék, not to the Új játék
        assertEquals("⚡ Gyors játék\nIndítás az előző játékosokkal és beállításokkal:\nAnna, Béla, Cili · 3 kör",
                ((TextView) activity.findViewById(R.id.ButtonQuickStart)).getText().toString());
    }

    @Test
    public void theQuickStartStartsAGameWithTheLastSettings() {
        gameState.start(4, true);
        gameState.setGoal(true, 12);
        gameState.setPasses(2);
        gameState.setInProgress(false);
        database.getWritableDatabase().execSQL("UPDATE players SET points = 5");
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        assertEquals("⚡ Gyors játék\nIndítás az előző játékosokkal és beállításokkal:\nAnna, Béla, Cili · 12 pontig",
                ((TextView) activity.findViewById(R.id.ButtonQuickStart)).getText().toString());

        activity.findViewById(R.id.ButtonQuickStart).performClick();

        Intent next = shadowOf(activity).getNextStartedActivity();
        assertEquals(QuestionActivity.class.getName(), next.getComponent().getClassName());
        assertEquals(true, gameState.isInProgress());
        assertEquals(4, gameState.getRounds());
        assertEquals(true, gameState.isPhoneReading());
        assertEquals(true, gameState.isByPoints());
        assertEquals(12, gameState.getTargetPoints());
        assertEquals("🥇  Anna - 0 pont\n🥈  Béla - 0 pont\n🥉  Cili - 0 pont", database.selectScoreboardText().trim());
    }

    // asking each other needs two players: the rounds screen says why
    @Test
    public void theQuickStartShowsTheSettingsWhenTheyCannotBeUsed() {
        database.insertPlayersForNewGame(new String[]{"Anna"}, new int[]{1});
        gameState.start(3, false);
        gameState.setPlayersAsk(true);
        gameState.setInProgress(false);
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        activity.findViewById(R.id.ButtonQuickStart).performClick();
        assertEquals(RoundActivity.class.getName(), shadowOf(activity).getNextStartedActivity().getComponent().getClassName());
        assertEquals(false, gameState.isInProgress());
    }
}
