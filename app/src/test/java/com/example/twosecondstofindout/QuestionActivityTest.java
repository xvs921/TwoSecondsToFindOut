package com.example.twosecondstofindout;

import android.content.Context;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.shadows.ShadowTextToSpeech;

import java.time.Duration;
import java.util.Locale;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.robolectric.Shadows.shadowOf;

// The game screen with a fresh database and a game of two players, the game master reads the questions
@RunWith(RobolectricTestRunner.class)
public class QuestionActivityTest {

    private Database database;

    @Before
    public void setUp() {
        Context context = RuntimeEnvironment.getApplication();
        database = new Database(context);
        database.insertPlayersForNewGame(new String[]{"Anna", "Béla"}, new int[]{1, 1});
        database.resetScores();
        new GameState(context).start(3, false);
    }

    @After
    public void tearDown() {
        database.close();
    }

    @Test
    public void theQuestionStaysWhenThePhoneIsTurned() {
        ActivityController<QuestionActivity> controller = Robolectric.buildActivity(QuestionActivity.class).setup();
        String question = questionText(controller.get());
        controller.recreate();
        assertEquals(question, questionText(controller.get()));
    }

    @Test
    public void theQuestionOfAnotherLevelIsAskedWhenTheLevelHasNone() {
        database.getWritableDatabase().execSQL("DELETE FROM question_topics WHERE topic = 1");
        ActivityController<QuestionActivity> controller = Robolectric.buildActivity(QuestionActivity.class).setup();
        assertEquals(android.view.View.VISIBLE, controller.get().findViewById(R.id.ButtonStartStop).getVisibility());
    }

    @Test
    public void aFlashTieBreakOfTwoIsDecidedByOneQuestion() {
        new GameState(RuntimeEnvironment.getApplication()).start(1, false);
        new GameState(RuntimeEnvironment.getApplication()).setFlashOnly(true);
        QuestionActivity activity = Robolectric.buildActivity(QuestionActivity.class).setup().get();
        // one round of 2 questions, nobody answers: Anna and Béla are tied
        answerFlash(activity, "Senki");
        answerFlash(activity, "Senki");
        assertEquals("Holtverseny!", ((TextView) activity.findViewById(R.id.RoundTitle)).getText().toString());
        activity.findViewById(R.id.ButtonNextRound).performClick();
        // the first to answer wins, the game is over: the results come after the last answer was seen
        answerFlash(activity, "Béla");
        assertEquals("🏅 Béla\n+1", feedbackText(activity));
        assertNull(shadowOf(activity).getNextStartedActivity());
        assertEquals(View.GONE, activity.findViewById(R.id.AnswerButtons).getVisibility());
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(QuestionActivity.RESULTS_DELAY_MS));
        assertEquals(ResultActivity.class.getName(), shadowOf(activity).getNextStartedActivity().getComponent().getClassName());
        assertEquals("🥇  Béla - 1 pont\n🥈  Anna - 0 pont", database.selectScoreboardText().trim());
    }

    @Test
    public void theTieBreakIsShownWhenEverybodyIsTiedInAGameToPoints() {
        GameState gameState = new GameState(RuntimeEnvironment.getApplication());
        gameState.setGoal(true, 1);
        QuestionActivity activity = Robolectric.buildActivity(QuestionActivity.class).setup().get();
        // both answer correctly: both have the target points, nobody drops out
        for (int i = 0; i < 2; i++) {
            activity.findViewById(R.id.ButtonStartStop).performClick();
            activity.findViewById(R.id.ButtonOk).performClick();
        }
        assertEquals("Holtverseny!", ((TextView) activity.findViewById(R.id.RoundTitle)).getText().toString());
        activity.findViewById(R.id.ButtonNextRound).performClick();
        assertEquals("Anna (szétszavazó)", ((TextView) activity.findViewById(R.id.CurrentPlayer)).getText().toString());
    }

    // the last answer of a round was marked wrong: it can be taken back on the standings too
    @Test
    public void theLastAnswerOfARoundCanBeUndoneOnTheStandings() {
        QuestionActivity activity = Robolectric.buildActivity(QuestionActivity.class).setup().get();
        activity.findViewById(R.id.ButtonStartStop).performClick();
        activity.findViewById(R.id.ButtonOk).performClick();
        String lastQuestion = questionText(activity);
        activity.findViewById(R.id.ButtonStartStop).performClick();
        activity.findViewById(R.id.ButtonOk).performClick();
        assertEquals("1. kör vége", ((TextView) activity.findViewById(R.id.RoundTitle)).getText().toString());
        assertEquals(View.VISIBLE, activity.findViewById(R.id.ButtonUndoRound).getVisibility());

        activity.findViewById(R.id.ButtonUndoRound).performClick();

        assertEquals(View.GONE, activity.findViewById(R.id.RoundArea).getVisibility());
        assertEquals(View.VISIBLE, activity.findViewById(R.id.AnswerButtons).getVisibility());
        assertEquals("Béla (1. kör / 3)", ((TextView) activity.findViewById(R.id.CurrentPlayer)).getText().toString());
        assertEquals(lastQuestion, questionText(activity));
        assertEquals("🥇  Anna - 1 pont\n🥈  Béla - 0 pont", database.selectScoreboardText().trim());
    }

    @Test
    public void theVolumeKeysSetTheVolumeOfTheBeepAndTheReading() {
        QuestionActivity activity = Robolectric.buildActivity(QuestionActivity.class).setup().get();
        assertEquals(android.media.AudioManager.STREAM_MUSIC, activity.getVolumeControlStream());
    }

    @Test
    public void sikerAndKesoAreShownForAMoment() {
        QuestionActivity activity = Robolectric.buildActivity(QuestionActivity.class).setup().get();
        activity.findViewById(R.id.ButtonStartStop).performClick();
        activity.findViewById(R.id.ButtonOk).performClick();
        assertEquals("✔ +1", feedbackText(activity));
        activity.findViewById(R.id.ButtonStartStop).performClick();
        activity.findViewById(R.id.ButtonNotOk).performClick();
        assertEquals("✘ Késő", feedbackText(activity));
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2));
        assertEquals(View.GONE, activity.findViewById(R.id.Feedback).getVisibility());
    }

    // the phone reads the questions: after Késő it also says the correct answer
    @Test
    public void thePhoneReadsTheCorrectAnswerAfterKeso() throws Exception {
        new GameState(RuntimeEnvironment.getApplication()).start(3, true);
        ShadowTextToSpeech.addLanguageAvailability(Locale.forLanguageTag("hu-HU"));
        QuestionActivity activity = Robolectric.buildActivity(QuestionActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        TextToSpeech textToSpeech = ShadowTextToSpeech.getLastTextToSpeechInstance();
        if (!"🔊 Felolvasás".contentEquals(((Button) activity.findViewById(R.id.ButtonStartStop)).getText())) {
            shadowOf(textToSpeech).getOnInitListener().onInit(TextToSpeech.SUCCESS);
        }
        activity.findViewById(R.id.ButtonStartStop).performClick();
        // the reading of the question ends, the timer starts
        java.lang.reflect.Field readingId = QuestionActivity.class.getDeclaredField("readingId");
        readingId.setAccessible(true);
        shadowOf(textToSpeech).getUtteranceProgressListener().onDone((String) readingId.get(activity));
        String answer = ((TextView) activity.findViewById(R.id.Answer)).getText().toString();

        activity.findViewById(R.id.ButtonNotOk).performClick();

        assertEquals("A helyes válasz: " + SpeechText.of(answer), shadowOf(textToSpeech).getLastSpokenText());
    }

    // the game master reads the questions: the phone says nothing after Késő
    @Test
    public void theGameMasterModeDoesNotReadTheAnswer() {
        QuestionActivity activity = Robolectric.buildActivity(QuestionActivity.class).setup().get();
        activity.findViewById(R.id.ButtonStartStop).performClick();
        activity.findViewById(R.id.ButtonNotOk).performClick();
        assertNull(ShadowTextToSpeech.getLastTextToSpeechInstance());
    }

    // other engines may read Hungarian with a foreign pronunciation, e.g. "s" as "sz"
    @Test
    public void theGoogleVoiceIsAskedFirst() throws Exception {
        new GameState(RuntimeEnvironment.getApplication()).start(3, true);
        Robolectric.buildActivity(QuestionActivity.class).setup();
        assertEquals(QuestionActivity.GOOGLE_TEXT_TO_SPEECH, requestedEngine(ShadowTextToSpeech.getLastTextToSpeechInstance()));
    }

    // e.g. the Hungarian voice of Google was not downloaded, the default engine of the phone may have one
    @Test
    public void withoutAHungarianGoogleVoiceTheDefaultEngineIsTried() throws Exception {
        new GameState(RuntimeEnvironment.getApplication()).start(3, true);
        android.content.pm.ResolveInfo google = new android.content.pm.ResolveInfo();
        google.serviceInfo = new android.content.pm.ServiceInfo();
        google.serviceInfo.packageName = QuestionActivity.GOOGLE_TEXT_TO_SPEECH;
        google.serviceInfo.name = "GoogleTtsService";
        shadowOf(RuntimeEnvironment.getApplication().getPackageManager())
                .addResolveInfoForIntent(new android.content.Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE), google);
        QuestionActivity activity = Robolectric.buildActivity(QuestionActivity.class).setup().get();
        TextToSpeech first = ShadowTextToSpeech.getLastTextToSpeechInstance();

        shadowOf(first).getOnInitListener().onInit(TextToSpeech.SUCCESS);

        TextToSpeech second = ShadowTextToSpeech.getLastTextToSpeechInstance();
        assertEquals(true, shadowOf(first).isShutdown());
        assertNull(requestedEngine(second));
        // no Hungarian there either: the game master reads
        shadowOf(second).getOnInitListener().onInit(TextToSpeech.SUCCESS);
        assertEquals("A telefonon nincs magyar felolvasó hang, a játékmester olvasson fel.", org.robolectric.shadows.ShadowToast.getTextOfLatestToast());
        assertEquals("Start", ((Button) activity.findViewById(R.id.ButtonStartStop)).getText().toString());
    }

    private static String requestedEngine(TextToSpeech textToSpeech) throws Exception {
        java.lang.reflect.Field engine = TextToSpeech.class.getDeclaredField("mRequestedEngine");
        engine.setAccessible(true);
        return (String) engine.get(textToSpeech);
    }

    private static String feedbackText(QuestionActivity activity) {
        TextView feedback = activity.findViewById(R.id.Feedback);
        assertEquals(View.VISIBLE, feedback.getVisibility());
        return feedback.getText().toString();
    }

    // Start, then the button of who answered first
    private static void answerFlash(QuestionActivity activity, String name) {
        activity.findViewById(R.id.ButtonStartStop).performClick();
        Button button = findButton(activity.findViewById(R.id.FlashButtons), name);
        assertNotNull(name, button);
        button.performClick();
    }

    private static Button findButton(View view, String text) {
        if (view instanceof Button && text.equals(((Button) view).getText().toString())) {
            return (Button) view;
        }
        if (view instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) {
                Button found = findButton(((ViewGroup) view).getChildAt(i), text);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static String questionText(QuestionActivity activity) {
        return ((TextView) activity.findViewById(R.id.Question)).getText().toString();
    }
}
