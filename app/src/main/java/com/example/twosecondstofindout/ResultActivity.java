package com.example.twosecondstofindout;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;

import android.content.Intent;
import android.database.Cursor;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import java.util.List;

public class ResultActivity extends AppCompatActivity {

    private TextView Scoreboard;
    private Button ButtonNewGame;
    private Button ButtonMainMenu;
    private Button ButtonUndoResult;
    private Database database;
    private SoundPool soundPool;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SystemBars.setUp(this);
        setContentView(R.layout.activity_result);
        // the volume keys set the volume of the fanfare
        setVolumeControlStream(android.media.AudioManager.STREAM_MUSIC);
        init();
        // once, not again when the phone is turned
        if (savedInstanceState == null) {
            celebrate();
        }
        // the game screen was closed: the back gesture goes to the main menu, instead of closing the app
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                ButtonMainMenu.performClick();
            }
        });
        ButtonNewGame.setOnClickListener(view -> {
            Intent intent = new Intent(ResultActivity.this, RoundActivity.class);
            startActivity(intent);
            finish();
        });
        // a mistake on the last question can still be fixed, the game goes on from there
        ButtonUndoResult.setOnClickListener(view -> {
            int questionId = database.undoLastAnswer();
            if (questionId < 0) {
                return;
            }
            database.deleteLastGameResult();
            new GameState(ResultActivity.this).setInProgress(true);
            Intent intent = new Intent(ResultActivity.this, QuestionActivity.class);
            intent.putExtra("questionId", questionId);
            startActivity(intent);
            finish();
        });
        ButtonMainMenu.setOnClickListener(view -> {
            Intent intent = new Intent(ResultActivity.this, MainActivity.class);
            startActivity(intent);
            finish();
        });
    }

    private void init() {
        Scoreboard = findViewById(R.id.Scoreboard);
        ButtonNewGame = findViewById(R.id.ButtonNewGame);
        ButtonMainMenu = findViewById(R.id.ButtonMainMenu);
        ButtonUndoResult = findViewById(R.id.ButtonUndoResult);
        database = new Database(this);

        // without the empty line after the last player
        Scoreboard.setText(database.selectScoreboardText().trim());
        // the best moments of this game
        StringBuilder highlights = new StringBuilder();
        List<String[]> rows = database.selectGameHighlights();
        for (String[] row : rows) {
            highlights.append(row[0]).append(": ").append(row[1]).append(" – ").append(row[2]).append('\n');
        }
        TextView highlightsText = findViewById(R.id.Highlights);
        highlightsText.setText(highlights.toString().trim());
        int visibility = rows.isEmpty() ? View.GONE : View.VISIBLE;
        highlightsText.setVisibility(visibility);
        findViewById(R.id.HighlightsTitle).setVisibility(visibility);
        ButtonUndoResult.setVisibility(database.hasAnswers() ? View.VISIBLE : View.GONE);
        String winner = selectWinner();
        if (winner != null) {
            ((TextView) findViewById(R.id.ResultTitle)).setText("🎉 " + winner + " nyert!");
        }
    }

    // the one with the most points, if there are more players and nobody has the same points
    private String selectWinner() {
        Cursor scoreboard = database.selectScoreboard();
        String winner = null;
        if (scoreboard.moveToFirst()) {
            String first = scoreboard.getString(0);
            int points = scoreboard.getInt(1);
            if (scoreboard.moveToNext() && scoreboard.getInt(1) < points) {
                winner = first;
            }
        }
        scoreboard.close();
        return winner;
    }

    // confetti, and a short fanfare if the signal sound is on
    private void celebrate() {
        ConfettiView.celebrate(this);
        if (!new GameState(this).isBeeping()) {
            return;
        }
        try {
            soundPool = new SoundPool.Builder().setMaxStreams(1).setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build();
            soundPool.setOnLoadCompleteListener((pool, sound, status) -> {
                if (status == 0) {
                    pool.play(sound, 1f, 1f, 1, 0, 1f);
                }
            });
            soundPool.load(this, R.raw.fanfare, 1);
        } catch (RuntimeException e) {
            // the results are shown without the sound
            soundPool = null;
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (soundPool != null) {
            soundPool.release();
        }
    }
}
