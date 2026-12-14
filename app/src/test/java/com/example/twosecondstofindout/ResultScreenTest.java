package com.example.twosecondstofindout;

import android.widget.TextView;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import static org.junit.Assert.assertEquals;

// The results with a fresh database and two players
@RunWith(RobolectricTestRunner.class)
public class ResultScreenTest {

    private Database database;

    @Before
    public void setUp() {
        database = new Database(RuntimeEnvironment.getApplication());
        database.insertPlayersForNewGame(new String[]{"Anna", "Béla"}, new int[]{1, 1});
        database.resetScores();
    }

    @After
    public void tearDown() {
        database.close();
    }

    @Test
    public void theWinnerIsCelebrated() {
        database.getWritableDatabase().execSQL("UPDATE players SET points = 3 WHERE name = 'Béla'");
        ResultActivity activity = Robolectric.buildActivity(ResultActivity.class).setup().get();
        assertEquals("🎉 Béla nyert!", ((TextView) activity.findViewById(R.id.ResultTitle)).getText().toString());
    }

    @Test
    public void withTheSamePointsThereIsNoWinnerInTheTitle() {
        ResultActivity activity = Robolectric.buildActivity(ResultActivity.class).setup().get();
        assertEquals("Eredmények", ((TextView) activity.findViewById(R.id.ResultTitle)).getText().toString());
    }
}
