package com.example.twosecondstofindout;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.io.File;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

// Every test starts with an empty database that holds the questions of res/raw/questions.txt
@RunWith(RobolectricTestRunner.class)
public class DatabaseTest {

    // a topic that has no questions in questions.txt, for the tests' own questions
    private static final int TEST_TOPIC = 9;
    // the questions of the file per topic: Gyerek, Felnőtt, Bibliai, Sport, Földrajz, Történelem, Tudomány.
    // The Felnőtt has its own questions and every Sport, Földrajz, Történelem and Tudomány question.
    private static final int[] FILE_QUESTIONS = {500, 1324, 500, 300, 300, 300, 300};

    private Context context;
    private Database database;

    @Before
    public void setUp() {
        context = RuntimeEnvironment.getApplication();
        database = new Database(context);
    }

    @After
    public void tearDown() {
        database.close();
    }

    //
    // QUESTIONS
    //

    @Test
    public void loadsQuestionsPerTopicFromFile() {
        assertEquals(7, Database.TOPICS.length);
        for (int topic = 1; topic <= Database.TOPICS.length; topic++) {
            assertEquals(Database.TOPICS[topic - 1], FILE_QUESTIONS[topic - 1], countQuestions(topic));
        }
    }

    // version 15 had the old texts: the update replaces them, the answers changed in the editor are kept
    @Test
    public void upgradeTo16ReplacesTheAmbiguousQuestionsAndCorrectsTheAnswers() {
        SQLiteDatabase db = database.getWritableDatabase();
        db.execSQL("UPDATE questions SET question = 'Melyik a legkisebb óceán?', answer = 'Északi-Jeges-tenger' WHERE question = 'Melyik óceánban fekszik Hawaii?'");
        db.execSQL("UPDATE questions SET question = 'Hány testvére volt Józsefnek?' WHERE question = 'Hány fivére volt Józsefnek?'");
        db.execSQL("UPDATE questions SET answer = 'Románia' WHERE question = 'Melyik országgal a leghosszabb Magyarország határa?'");
        db.execSQL("UPDATE questions SET answer = 'Saját válasz' WHERE question = 'Melyik földrészen élnek vadon zsiráfok?'");
        int hawaii = findQuestionId("Melyik a legkisebb óceán?");
        int count = countAllQuestions();

        database.onUpgrade(db, 15, 16);

        assertEquals(hawaii, findQuestionId("Melyik óceánban fekszik Hawaii?"));
        assertEquals("Csendes-óceán", answerOf("Melyik óceánban fekszik Hawaii?"));
        assertEquals("11", answerOf("Hány fivére volt Józsefnek?"));
        assertEquals("Szlovákia", answerOf("Melyik országgal a leghosszabb Magyarország határa?"));
        assertEquals("Saját válasz", answerOf("Melyik földrészen élnek vadon zsiráfok?"));
        assertNull(answerOf("Melyik a legkisebb óceán?"));
        assertEquals(count, countAllQuestions());
    }

    private String answerOf(String question) {
        Cursor cursor = database.getReadableDatabase().rawQuery("SELECT answer FROM questions WHERE question = ?", new String[]{question});
        String answer = cursor.moveToFirst() ? cursor.getString(0) : null;
        cursor.close();
        return answer;
    }

    @Test
    public void felnottHasEverySportFoldrajzTortenelemAndTudomanyQuestion() {
        SQLiteDatabase db = database.getReadableDatabase();
        Cursor missing = db.rawQuery("SELECT question_id FROM question_topics WHERE topic IN (4, 5, 6, 7) "
                + "AND question_id NOT IN (SELECT question_id FROM question_topics WHERE topic = 2)", null);
        assertEquals(0, missing.getCount());
        missing.close();
    }

    @Test
    public void questionOfTheFileCanBeInMoreTopics() {
        int water = findQuestionId("Mi a víz kémiai képlete?");
        assertArrayEquals(new int[]{2, 7}, database.selectQuestionTopics(water));
    }

    @Test
    public void questionInMoreTopicsIsListedInEach() {
        database.saveQuestion(-1, new int[]{TEST_TOPIC, TEST_TOPIC + 1}, "Közös?", "Igen");
        assertEquals(1, countQuestions(TEST_TOPIC));
        assertEquals(1, countQuestions(TEST_TOPIC + 1));
    }

    @Test
    public void usedQuestionIsNotDrawnInItsOtherTopicEither() {
        database.saveQuestion(-1, new int[]{TEST_TOPIC, TEST_TOPIC + 1}, "Közös?", "Igen");
        database.saveQuestion(-1, new int[]{TEST_TOPIC + 1}, "Csak a másikban?", "Igen");
        int shared = drawQuestion(TEST_TOPIC);
        assertTrue(shared != drawQuestion(TEST_TOPIC + 1));
    }

    @Test
    public void editingTopicsMovesTheQuestion() {
        int id = addTestQuestion("Áthelyezett?", "Igen");
        database.saveQuestion(id, new int[]{TEST_TOPIC + 1}, "Áthelyezett?", "Igen");
        assertEquals(0, countQuestions(TEST_TOPIC));
        assertArrayEquals(new int[]{TEST_TOPIC + 1}, database.selectQuestionTopics(id));
    }

    @Test
    public void randomQuestionDoesNotRepeatUntilTopicIsUsedUp() {
        database.saveQuestion(-1, new int[]{TEST_TOPIC}, "Q1", "A1");
        database.saveQuestion(-1, new int[]{TEST_TOPIC}, "Q2", "A2");
        database.saveQuestion(-1, new int[]{TEST_TOPIC}, "Q3", "A3");

        Set<Integer> drawn = new HashSet<>();
        for (int i = 0; i < 3; i++) {
            drawn.add(drawQuestion(TEST_TOPIC));
        }
        assertEquals(3, drawn.size());

        // all three used: the topic starts over instead of running out
        assertTrue(drawn.contains(drawQuestion(TEST_TOPIC)));
    }

    @Test
    public void randomQuestionOfEmptyTopicIsNull() {
        assertNull(database.selectRandomQuestion(TEST_TOPIC));
    }

    @Test
    public void questionOfAnyTopicStartsOverWhenEveryQuestionWasUsed() {
        database.getWritableDatabase().execSQL("DELETE FROM questions");
        int id = addTestQuestion("Az egyetlen?", "Igen");
        database.markQuestionUsed(id);
        Cursor question = database.selectRandomQuestionOfAnyTopic();
        assertTrue(question.moveToFirst());
        assertEquals(id, question.getInt(0));
        question.close();
    }

    @Test
    public void existingQuestionIsFoundByItsText() {
        int id = addTestQuestion("Megvan már?", "Igen");
        assertEquals(id, database.findQuestionId("  Megvan már? "));
        assertEquals(-1, database.findQuestionId("Nincs ilyen kérdés?"));
    }

    @Test
    public void questionOfAnyTopicIsNullWithoutQuestions() {
        database.getWritableDatabase().execSQL("DELETE FROM questions");
        assertNull(database.selectRandomQuestionOfAnyTopic());
    }

    @Test
    public void questionCanBeAddedEditedAndDeleted() {
        database.saveQuestion(-1, new int[]{TEST_TOPIC}, "  Mi a kérdés?  ", " Válasz ");
        Cursor questions = database.selectQuestions(TEST_TOPIC);
        assertTrue(questions.moveToFirst());
        int id = questions.getInt(0);
        assertEquals("Mi a kérdés?", questions.getString(1));
        assertEquals("Válasz", questions.getString(2));
        questions.close();

        database.saveQuestion(id, new int[]{TEST_TOPIC}, "Új kérdés", "Új válasz");
        Cursor edited = database.selectQuestion(id);
        assertTrue(edited.moveToFirst());
        assertEquals("Új kérdés", edited.getString(0));
        assertEquals("Új válasz", edited.getString(1));
        edited.close();

        database.deleteQuestion(id);
        assertEquals(0, countQuestions(TEST_TOPIC));
        assertEquals(0, database.selectQuestionTopics(id).length);
    }

    //
    // PLAYERS AND TURNS
    //

    @Test
    public void emptyNamesAreSkippedAndApostropheWorks() {
        database.insertPlayersForNewGame(new String[]{"O'Brien", "", "   ", null}, new int[]{1, 2, 3, 2});
        assertEquals(1, database.countPlayers());
        List<Database.Player> players = database.selectPlayers();
        assertEquals("O'Brien", players.get(0).name);
        assertEquals(1, players.get(0).topic);
    }

    @Test
    public void playersTakeTurnsAndSikerGivesAPoint() {
        startGame("Anna", "Béla");
        int anna = nextPlayerId();
        database.savePlayerAnswer(anna, 1, true);

        int bela = nextPlayerId();
        assertTrue(anna != bela);
        database.savePlayerAnswer(bela, 2, false);

        assertEquals(anna, nextPlayerId());
        assertArrayEquals(new int[]{1, 1}, database.selectActiveAnsweredRange());
        Cursor scoreboard = database.selectScoreboard();
        assertTrue(scoreboard.moveToFirst());
        assertEquals("Anna", scoreboard.getString(0));
        assertEquals(1, scoreboard.getInt(1));
        scoreboard.close();
    }

    @Test
    public void undoRestoresScoreTurnAndQuestion() {
        startGame("Anna", "Béla");
        int anna = nextPlayerId();
        database.savePlayerAnswer(anna, 42, true);

        assertEquals(42, database.undoLastAnswer());
        assertEquals(anna, nextPlayerId());
        assertFalse(database.hasAnswers());
        assertEquals(0, database.selectTotals()[1]);
        Cursor scoreboard = database.selectScoreboard();
        assertTrue(scoreboard.moveToFirst());
        assertEquals(0, scoreboard.getInt(1));
        scoreboard.close();

        assertEquals(-1, database.undoLastAnswer());
    }

    @Test
    public void newGameWithSamePlayersResetsScores() {
        startGame("Anna", "Béla");
        database.savePlayerAnswer(nextPlayerId(), 1, true);
        database.resetScores();
        assertFalse(database.hasAnswers());
        assertArrayEquals(new int[]{0, 0}, database.selectActiveAnsweredRange());
        // the statistics are kept
        assertEquals(1, database.selectTotals()[1]);
    }

    //
    // TIE-BREAK
    //

    @Test
    public void tieBreakKeepsOnlyTheLeaders() {
        startGame("Anna", "Béla", "Cili");
        database.savePlayerAnswer(nextPlayerId(), 1, true);
        database.savePlayerAnswer(nextPlayerId(), 2, true);
        database.savePlayerAnswer(nextPlayerId(), 3, false);

        assertEquals(2, database.keepLeadersActive());
        assertEquals("Anna, Béla", database.selectActivePlayerNames());
    }

    @Test
    public void tieBreakEndsWithOneLeader() {
        startGame("Anna", "Béla");
        database.savePlayerAnswer(nextPlayerId(), 1, true);
        database.savePlayerAnswer(nextPlayerId(), 2, false);
        assertEquals(1, database.keepLeadersActive());
    }

    @Test
    public void undoAfterTieBreakBringsBackTheDroppedPlayer() {
        startGame("Anna", "Béla", "Cili");
        database.savePlayerAnswer(nextPlayerId(), 1, true);
        database.savePlayerAnswer(nextPlayerId(), 2, true);
        int cili = nextPlayerId();
        database.savePlayerAnswer(cili, 3, false);
        database.keepLeadersActive();

        database.undoLastAnswer();
        assertEquals("Anna, Béla, Cili", database.selectActivePlayerNames());
        assertEquals(cili, nextPlayerId());
    }

    @Test
    public void keepLeadersActiveTwiceDropsNobodyMore() {
        startGame("Anna", "Béla", "Cili");
        database.savePlayerAnswer(nextPlayerId(), 1, true);
        database.savePlayerAnswer(nextPlayerId(), 2, true);
        database.savePlayerAnswer(nextPlayerId(), 3, false);
        database.keepLeadersActive();
        // e.g. the game was continued at the end of a round
        assertEquals(2, database.keepLeadersActive());

        database.undoLastAnswer();
        assertEquals("Anna, Béla, Cili", database.selectActivePlayerNames());
    }

    //
    // STATISTICS
    //

    @Test
    public void statisticsCountGamesAnswersAndWins() {
        startGame("Anna", "Béla");
        database.savePlayerAnswer(nextPlayerId(), 1, true);
        database.savePlayerAnswer(nextPlayerId(), 2, false);
        database.saveGameResult();

        assertArrayEquals(new int[]{1, 2, 1}, database.selectTotals());
        Cursor players = database.selectPlayerStatistics();
        assertTrue(players.moveToFirst());
        assertEquals("Anna", players.getString(0));
        assertEquals(1, players.getInt(1));
        assertEquals(1, players.getInt(2));
        assertEquals(1, players.getInt(3));
        players.close();
    }

    @Test
    public void undoOnResultsScreenRemovesTheWin() {
        startGame("Anna");
        database.savePlayerAnswer(nextPlayerId(), 1, true);
        database.saveGameResult();
        database.undoLastAnswer();
        database.deleteLastGameResult();
        assertArrayEquals(new int[]{0, 0, 0}, database.selectTotals());
    }

    @Test
    public void hardestQuestionsNeedTwoAnswers() {
        int question = addTestQuestion("Nehéz?", "Igen");
        startGame("Anna", "Béla");
        database.savePlayerAnswer(nextPlayerId(), question, false);
        assertFalse(hardestContains("Nehéz?"));

        database.savePlayerAnswer(nextPlayerId(), question, false);
        assertTrue(hardestContains("Nehéz?"));
    }

    @Test
    public void statisticsCanBeDeleted() {
        startGame("Anna");
        database.savePlayerAnswer(nextPlayerId(), 1, true);
        database.saveGameResult();
        database.deleteStatistics();
        assertArrayEquals(new int[]{0, 0, 0}, database.selectTotals());
    }

    //
    // BACKUP
    //

    @Test
    public void restoreBringsBackQuestionsAndStatistics() throws JSONException {
        int question = addTestQuestion("Saját kérdés?", "Saját válasz");
        startGame("Anna");
        database.savePlayerAnswer(nextPlayerId(), question, true);
        database.saveGameResult();
        int questionsBefore = countAllQuestions();
        String backup = database.exportJson();

        database.deleteQuestion(question);
        database.deleteStatistics();
        int restored = database.importJson(backup, true);

        assertEquals(questionsBefore, restored);
        assertEquals(questionsBefore, countAllQuestions());
        assertArrayEquals(new int[]{2, 7}, database.selectQuestionTopics(findQuestionId("Mi a víz kémiai képlete?")));
        assertArrayEquals(new int[]{1, 1, 1}, database.selectTotals());
        // the statistics still point to the same question
        assertTrue(hardestOrAnyHistoryFor(question));
        Cursor restoredQuestion = database.selectQuestion(question);
        assertTrue(restoredQuestion.moveToFirst());
        assertEquals("Saját kérdés?", restoredQuestion.getString(0));
        restoredQuestion.close();
    }

    @Test
    public void addingQuestionsFromFileSkipsExistingOnes() throws JSONException {
        int question = addTestQuestion("Barátom kérdése?", "Igen");
        String backup = database.exportJson();
        assertEquals(0, database.importJson(backup, false));

        database.deleteQuestion(question);
        assertEquals(1, database.importJson(backup, false));
        assertEquals(1, countQuestions(TEST_TOPIC));
    }

    @Test
    public void addingQuestionsFromFileAddsMissingTopics() throws JSONException {
        int question = addTestQuestion("Kétkategóriás?", "Igen");
        database.saveQuestion(question, new int[]{TEST_TOPIC, TEST_TOPIC + 1}, "Kétkategóriás?", "Igen");
        String backup = database.exportJson();
        database.saveQuestion(question, new int[]{TEST_TOPIC}, "Kétkategóriás?", "Igen");

        assertEquals(0, database.importJson(backup, false));
        assertArrayEquals(new int[]{TEST_TOPIC, TEST_TOPIC + 1}, database.selectQuestionTopics(question));
    }

    @Test
    public void oldBackupWithOneTopicCanBeRestored() throws JSONException {
        String backup = "{\"app\": \"TwoSecondsToFindOut\", \"version\": 1, \"questions\": ["
                + "{\"id\": 1, \"topic\": 2, \"question\": \"Régi mentés?\", \"answer\": \"Igen\"}]}";
        assertEquals(1, database.importJson(backup, true));
        assertArrayEquals(new int[]{2}, database.selectQuestionTopics(1));
        assertEquals(1, countAllQuestions());
    }

    @Test
    public void questionsCanBeSavedWithoutTheStatistics() throws JSONException {
        startGame("Anna");
        database.savePlayerAnswer(nextPlayerId(), drawQuestion(1), true);
        database.saveGameResult();
        database.saveQuestion(-1, new int[]{TEST_TOPIC}, "Saját kérdés?", "Igen");

        assertTrue(Database.backupHasStatistics(database.exportJson()));
        assertFalse(Database.backupHasStatistics(database.exportJson(false)));
        JSONObject backup = new JSONObject(database.exportJson(false));
        assertFalse(backup.has("history"));
        assertFalse(backup.has("games"));
        assertFalse(backup.has("flash_history"));
        assertEquals(countAllQuestions(), backup.getJSONArray("questions").length());

        // it cannot replace everything, the statistics stay
        try {
            database.importJson(backup.toString(), true);
            org.junit.Assert.fail();
        } catch (Database.QuestionsOnlyException expected) {
            // the file has only questions
        }
        assertEquals(1, database.selectTotals()[0]);
        // its questions can be added on another phone
        database.deleteQuestion(findQuestionId("Saját kérdés?"));
        assertEquals(1, database.importJson(backup.toString(), false));
        assertEquals(1, database.selectTotals()[0]);
    }

    @Test
    public void foreignFileIsRejected() {
        assertImportFails("nem json");
        assertImportFails("{\"app\": \"Valami más\", \"version\": 1, \"questions\": []}");
        assertImportFails("{\"app\": \"TwoSecondsToFindOut\", \"version\": 99, \"questions\": []}");
    }

    @Test
    public void brokenBackupChangesNothing() throws JSONException {
        JSONObject backup = new JSONObject(database.exportJson());
        JSONArray questions = backup.getJSONArray("questions");
        questions.getJSONObject(5).remove("answer");

        assertImportFails(backup.toString());
        assertEquals(FILE_QUESTIONS[0], countQuestions(1));
    }

    //
    // MIGRATION
    //

    @Test
    public void upgradeFromVersion4KeepsQuestionsAndAddsStatistics() {
        database.close();
        context.deleteDatabase(Database.DATABASE_NAME);
        File file = context.getDatabasePath(Database.DATABASE_NAME);
        file.getParentFile().mkdirs();
        SQLiteDatabase old = SQLiteDatabase.openOrCreateDatabase(file, null);
        old.execSQL("CREATE TABLE questions(id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, topic INTEGER NOT NULL, question VARCHAR(350) NOT NULL, answer VARCHAR(200) NOT NULL, used INTEGER DEFAULT 0)");
        old.execSQL("CREATE TABLE players(id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name VARCHAR(200), topic INTEGER DEFAULT 2, answered INTEGER DEFAULT 0, points INTEGER DEFAULT 0, active INTEGER DEFAULT 1)");
        old.execSQL("CREATE TABLE answers(id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, player_id INTEGER NOT NULL, question_id INTEGER NOT NULL, points INTEGER NOT NULL, deactivated TEXT DEFAULT '')");
        old.execSQL("INSERT INTO questions(topic, question, answer) VALUES (9, 'Régi saját kérdés?', 'Igen')");
        old.execSQL("INSERT INTO players(name) VALUES ('Anna')");
        old.setVersion(4);
        old.close();

        database = new Database(context);
        assertEquals(1, countQuestions(TEST_TOPIC));
        // the new questions of the file are added too
        assertEquals(FILE_QUESTIONS[0], countQuestions(1));
        assertEquals(1, database.countPlayers());
        database.savePlayerAnswer(nextPlayerId(), 1, true);
        assertArrayEquals(new int[]{0, 1, 1}, database.selectTotals());
        assertEquals(1, database.undoLastAnswer());
    }

    @Test
    public void upgradeFromVersion5KeepsOwnQuestionsAndAddsTopics() {
        database.close();
        context.deleteDatabase(Database.DATABASE_NAME);
        File file = context.getDatabasePath(Database.DATABASE_NAME);
        file.getParentFile().mkdirs();
        SQLiteDatabase old = SQLiteDatabase.openOrCreateDatabase(file, null);
        old.execSQL("CREATE TABLE questions(id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, topic INTEGER NOT NULL, question VARCHAR(350) NOT NULL, answer VARCHAR(200) NOT NULL, used INTEGER DEFAULT 0)");
        old.execSQL("CREATE TABLE players(id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name VARCHAR(200), topic INTEGER DEFAULT 2, answered INTEGER DEFAULT 0, points INTEGER DEFAULT 0, active INTEGER DEFAULT 1)");
        old.execSQL("CREATE TABLE answers(id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, player_id INTEGER NOT NULL, question_id INTEGER NOT NULL, points INTEGER NOT NULL, deactivated TEXT DEFAULT '', history_id INTEGER DEFAULT 0)");
        old.execSQL("CREATE TABLE history(id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, player_name VARCHAR(200) NOT NULL, topic INTEGER NOT NULL, question_id INTEGER NOT NULL, success INTEGER NOT NULL, played_at INTEGER NOT NULL)");
        old.execSQL("CREATE TABLE games(id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, winner VARCHAR(200) NOT NULL, played_at INTEGER NOT NULL)");
        // a question of the old file with one topic, and an own question
        old.execSQL("INSERT INTO questions(topic, question, answer) VALUES (2, 'Mi a víz kémiai képlete?', 'H2O')");
        // a question of the old file that was reworded since
        old.execSQL("INSERT INTO questions(topic, question, answer) VALUES (3, 'Melyik a Biblia leghosszabb könyve?', 'Zsoltárok')");
        old.execSQL("INSERT INTO questions(topic, question, answer) VALUES (9, 'Saját kérdés?', 'Igen')");
        old.execSQL("INSERT INTO games(winner, played_at) VALUES ('Anna', 1)");
        old.setVersion(5);
        old.close();

        database = new Database(context);
        assertEquals(1, countQuestions(TEST_TOPIC));
        // the old question got its new topic and is not duplicated
        assertArrayEquals(new int[]{2, 7}, database.selectQuestionTopics(findQuestionId("Mi a víz kémiai képlete?")));
        // the reworded question is renamed, not added again
        assertArrayEquals(new int[]{3}, database.selectQuestionTopics(findQuestionId("Melyik bibliai könyvnek van a legtöbb fejezete?")));
        for (int topic = 1; topic <= Database.TOPICS.length; topic++) {
            assertEquals(FILE_QUESTIONS[topic - 1], countQuestions(topic));
        }
        assertEquals(1, database.selectTotals()[0]);
    }

    //
    // QUESTIONS MARKED AS WRONG
    //

    @Test
    public void questionCanBeFlaggedAndUnflagged() {
        int question = addTestQuestion("Rossz kérdés?", "Rossz válasz");
        assertFalse(database.isQuestionFlagged(question));

        database.setQuestionFlagged(question, true);
        assertTrue(database.isQuestionFlagged(question));
        Cursor flagged = database.selectFlaggedQuestions();
        assertEquals(1, flagged.getCount());
        assertTrue(flagged.moveToFirst());
        assertEquals(question, flagged.getInt(0));
        assertEquals("Rossz kérdés?", flagged.getString(1));
        // the list shows a flag, the editor gets the plain text
        assertEquals("⚑ Rossz kérdés?", flagged.getString(3));
        flagged.close();

        database.setQuestionFlagged(question, false);
        assertFalse(database.isQuestionFlagged(question));
        Cursor none = database.selectFlaggedQuestions();
        assertEquals(0, none.getCount());
        none.close();
    }

    @Test
    public void topicListShowsFlagOnlyOnFlaggedQuestions() {
        int flaggedQuestion = addTestQuestion("Jelölt?", "Igen");
        addTestQuestion("Jó kérdés?", "Igen");
        database.setQuestionFlagged(flaggedQuestion, true);

        Cursor questions = database.selectQuestions(TEST_TOPIC);
        Set<String> shown = new HashSet<>();
        while (questions.moveToNext()) {
            shown.add(questions.getString(3));
        }
        questions.close();
        assertTrue(shown.contains("⚑ Jelölt?"));
        assertTrue(shown.contains("Jó kérdés?"));
    }

    @Test
    public void restoreKeepsFlags() throws JSONException {
        int question = addTestQuestion("Jelölt kérdés?", "Válasz");
        database.setQuestionFlagged(question, true);
        String backup = database.exportJson();

        database.setQuestionFlagged(question, false);
        database.importJson(backup, true);

        assertTrue(database.isQuestionFlagged(question));
    }

    //
    // TEAMS
    //

    @Test
    public void teamMembersAreSavedAndAnswerInTurns() {
        database.insertPlayersForNewGame(new String[]{"Pirosak", "Kékek"}, new int[]{1, 1},
                new String[]{" Anna, Béla ,, Cili ", null}, new int[]{2000, 2000});

        List<Database.Player> players = database.selectPlayers();
        assertEquals(3, players.get(0).members.size());
        assertEquals("Béla", players.get(0).members.get(1).name);
        assertTrue(players.get(1).members.isEmpty());

        int pirosak = nextPlayerId();
        assertEquals("Anna", database.selectMemberOnTurn(pirosak, 0).name);
        assertEquals("Béla", database.selectMemberOnTurn(pirosak, 1).name);
        assertEquals("Cili", database.selectMemberOnTurn(pirosak, 2).name);
        assertEquals("Anna", database.selectMemberOnTurn(pirosak, 3).name);
    }

    @Test
    public void noMemberOnTurnWithoutTeam() {
        startGame("Anna");
        assertNull(database.selectMemberOnTurn(nextPlayerId(), 0));
    }

    @Test
    public void everyMemberHasTheirOwnLevelAndTime() {
        database.insertPlayersForNewGame(List.of(team("Pirosak",
                new Database.Member("Anna", 1, 4000), new Database.Member("Béla", 2, 1500), new Database.Member("  ", 3, 2000))));

        List<Database.Player> players = database.selectPlayers();
        // members without a name are left out
        assertEquals(2, players.get(0).members.size());
        Database.Member bela = database.selectMemberOnTurn(nextPlayerId(), 1);
        assertEquals("Béla", bela.name);
        assertEquals(2, bela.topic);
        assertEquals(1500, bela.answerMs);
    }

    @Test
    public void theFirstPlayerOfATeamGameIsAMember() {
        database.insertPlayersForNewGame(List.of(
                team("Pirosak", new Database.Member("Anna", 1, 2000)),
                team("Kékek", new Database.Member("Cili", 1, 2000))));
        assertEquals("Pirosak · Anna", database.selectFirstPlayerName());
        org.junit.Assert.assertArrayEquals(new String[]{"Cili", "Kékek"}, database.selectFirstAsker());
    }

    //
    // TEAM STATISTICS
    //

    @Test
    public void teamAnswersCountForTheMemberAndForTheTeam() {
        database.insertPlayersForNewGame(new String[]{"Pirosak", "Kékek"}, new int[]{1, 1},
                new String[]{"Anna, Béla", "Cili, Dani"}, new int[]{2000, 2000});
        // Anna ✓, Cili ✗, Béla ✓, Dani ✓
        int pirosak = nextPlayerId();
        database.savePlayerAnswer(pirosak, drawQuestion(1), true);
        int kekek = nextPlayerId();
        database.savePlayerAnswer(kekek, drawQuestion(1), false);
        database.savePlayerAnswer(pirosak, drawQuestion(1), true);
        database.savePlayerAnswer(kekek, drawQuestion(1), true);
        database.saveGameResult();
        // Anna also played alone, and won
        startGame("Anna", "Cili");
        database.savePlayerAnswer(nextPlayerId(), drawQuestion(1), true);
        database.saveGameResult();

        Cursor players = database.selectPlayerStatistics();
        assertTrue(players.moveToFirst());
        assertEquals("Anna", players.getString(0));
        assertEquals(2, players.getInt(1));
        assertEquals(2, players.getInt(2));
        // the team win is not hers
        assertEquals(1, players.getInt(3));
        Set<String> names = new HashSet<>();
        do {
            names.add(players.getString(0));
        } while (players.moveToNext());
        players.close();
        assertEquals(Set.of("Anna", "Béla", "Cili", "Dani"), names);

        Cursor teams = database.selectTeamStatistics();
        assertEquals(2, teams.getCount());
        assertTrue(teams.moveToFirst());
        assertEquals("Pirosak", teams.getString(0));
        assertEquals(2, teams.getInt(1));
        assertEquals(2, teams.getInt(2));
        assertEquals(1, teams.getInt(3));
        assertTrue(teams.moveToNext());
        assertEquals("Kékek", teams.getString(0));
        assertEquals(1, teams.getInt(2));
        assertEquals(0, teams.getInt(3));
        teams.close();
    }

    @Test
    public void noTeamStatisticsWithoutTeamGames() {
        startGame("Anna");
        database.savePlayerAnswer(nextPlayerId(), drawQuestion(1), true);
        Cursor teams = database.selectTeamStatistics();
        assertEquals(0, teams.getCount());
        teams.close();
    }

    @Test
    public void winnerWithOnlyFlashPointsIsInThePlayerStatistics() {
        // before version 12: a standard game won with the point of a flash round, without an answered question
        startGame("Anna", "Béla");
        database.saveFlashAnswer(nextPlayerId(), drawQuestion(1));
        database.saveGameResult();

        Cursor players = database.selectPlayerStatistics();
        assertTrue(players.moveToFirst());
        assertEquals("Anna", players.getString(0));
        assertEquals(0, players.getInt(1));
        assertEquals(0, players.getInt(2));
        assertEquals(1, players.getInt(3));
        assertFalse(players.moveToNext());
        players.close();
    }

    @Test
    public void teamWinnerWithOnlyFlashPointsIsInTheTeamStatistics() {
        database.insertPlayersForNewGame(new String[]{"Pirosak", "Kékek"}, new int[]{1, 1},
                new String[]{"Anna", "Cili"}, new int[]{2000, 2000});
        database.saveFlashAnswer(nextPlayerId(), drawQuestion(1));
        database.saveGameResult();

        Cursor teams = database.selectTeamStatistics();
        assertTrue(teams.moveToFirst());
        assertEquals("Pirosak", teams.getString(0));
        assertEquals(0, teams.getInt(1));
        assertEquals(1, teams.getInt(3));
        assertFalse(teams.moveToNext());
        teams.close();
        // the team win is not a win of a person
        Cursor players = database.selectPlayerStatistics();
        assertEquals(0, players.getCount());
        players.close();
    }

    // „Bárki válaszolhat”: Anna, Béla and Cili are tied for the first place after the last question
    private void startFlashTieBreak() {
        startGame("Anna", "Béla", "Cili");
        database.saveFlashAnswer(0, drawQuestion(1));
        assertEquals(3, database.keepLeadersActive());
        database.startTieBreak();
    }

    @Test
    public void flashTieBreakPlacesTheFirstToAnswerOneByOne() {
        startFlashTieBreak();
        assertTrue(database.isTieBreak());
        assertTrue(database.isTieBreakStarting());
        // 3 tied: the first one gets ahead of 2, nobody answering places nobody, the second one gets ahead of 1
        assertEquals(2, database.saveFlashTieBreakAnswer(playerId("Anna"), drawQuestion(1), -1));
        assertFalse(database.isTieBreakStarting());
        assertEquals(0, database.saveFlashTieBreakAnswer(0, drawQuestion(1), -1));
        assertEquals(2, database.countActivePlayers());
        assertEquals(1, database.saveFlashTieBreakAnswer(playerId("Béla"), drawQuestion(1), -1));
        assertEquals(1, database.countActivePlayers());
        assertEquals("Cili", database.selectActivePlayerNames());
        assertEquals(2, points("Anna"));
        assertEquals(1, points("Béla"));
        assertEquals(0, points("Cili"));
        database.saveGameResult(true);
        assertEquals("Anna", database.selectMostWinsInARow()[0]);
    }

    @Test
    public void undoingAPlaceBringsThePlayerBackIntoTheTieBreak() {
        startFlashTieBreak();
        int question = drawQuestion(1);
        database.saveFlashTieBreakAnswer(playerId("Anna"), question, -1);
        assertEquals(question, database.undoLastAnswer());
        assertEquals(3, database.countActivePlayers());
        assertEquals(0, points("Anna"));
        assertTrue(database.isTieBreakStarting());
    }

    @Test
    public void undoingTheLastQuestionBeforeTheTieBreakEndsIt() {
        startFlashTieBreak();
        database.undoLastAnswer();
        assertFalse(database.isTieBreak());
    }

    @Test
    public void theOnesOutOfTheFlashTieBreakAsk() {
        startGame("Anna", "Béla", "Cili");
        database.saveFlashAnswer(playerId("Anna"), drawQuestion(1));
        database.saveFlashAnswer(playerId("Béla"), drawQuestion(1));
        // Anna and Béla are tied, Cili is out of the tie-break: she asks every question of it
        assertEquals(2, database.keepLeadersActive());
        database.startTieBreak();
        for (int question = 2; question < 5; question++) {
            assertEquals("Cili", database.selectFlashAsker(question, true)[0]);
        }
        // when everybody is in it, the phone goes on as before
        assertEquals(database.selectFlashAsker(2)[0], database.selectFlashAsker(2, false)[0]);
    }

    @Test
    public void flashQuestionsAreInTheFlashStatistics() {
        // „Bárki válaszolhat”: Anna answers first, then nobody, then Béla while Cili asks
        startGame("Anna", "Béla", "Cili");
        database.saveFlashAnswer(playerId("Anna"), drawQuestion(1));
        database.saveFlashAnswer(0, drawQuestion(1));
        database.saveFlashAnswer(playerId("Béla"), drawQuestion(1), playerId("Cili"));
        database.saveGameResult(true);

        Cursor players = database.selectFlashPlayerStatistics();
        // name, got, answered first, wins
        assertTrue(players.moveToFirst());
        assertRow(players, "Anna", 3, 1, 1);
        assertTrue(players.moveToNext());
        assertRow(players, "Béla", 3, 1, 0);
        assertTrue(players.moveToNext());
        // she asked the last one, so she did not get it
        assertRow(players, "Cili", 2, 0, 0);
        players.close();
        // the flash questions and the „Bárki válaszolhat” win are not in the standard games
        Cursor standard = database.selectPlayerStatistics();
        assertEquals(0, standard.getCount());
        standard.close();
        assertEquals(0, database.selectTotals()[1]);
    }

    @Test
    public void flashQuestionsOfATeamGameAreInTheFlashTeamStatistics() {
        database.insertPlayersForNewGame(new String[]{"Pirosak", "Kékek"}, new int[]{1, 1},
                new String[]{"Anna, Béla", "Cili"}, new int[]{2000, 2000});
        database.saveFlashAnswer(playerId("Pirosak"), drawQuestion(1));
        database.saveGameResult(true);

        Cursor teams = database.selectFlashTeamStatistics();
        assertTrue(teams.moveToFirst());
        assertRow(teams, "Pirosak", 1, 1, 1);
        assertTrue(teams.moveToNext());
        assertRow(teams, "Kékek", 1, 0, 0);
        teams.close();
        // the team got the point, not a member
        Cursor players = database.selectFlashPlayerStatistics();
        assertEquals(0, players.getCount());
        players.close();
        Cursor standard = database.selectTeamStatistics();
        assertEquals(0, standard.getCount());
        standard.close();
    }

    @Test
    public void theMembersOfATeamAreKeptForTheStatistics() {
        database.insertPlayersForNewGame(new String[]{"Pirosak", "Kékek"}, new int[]{1, 1},
                new String[]{"Anna, Béla", "Cili"}, new int[]{2000, 2000});
        // a standard game: Anna and Béla answer for the Pirosak
        database.savePlayerAnswer(playerId("Pirosak"), drawQuestion(1), true);
        database.savePlayerAnswer(playerId("Kékek"), drawQuestion(1), true);
        database.savePlayerAnswer(playerId("Pirosak"), drawQuestion(1), false);
        assertEquals("Anna, Béla", database.selectTeamMembers("Pirosak", false));
        assertEquals("Cili", database.selectTeamMembers("Kékek", false));
        // „Bárki válaszolhat”: the team gets the question, its members are kept with it
        database.saveFlashAnswer(playerId("Kékek"), drawQuestion(1));
        assertEquals("Anna, Béla", database.selectTeamMembers("Pirosak", true));
        assertEquals("Cili", database.selectTeamMembers("Kékek", true));
        // another game of the Pirosak with Dani
        database.insertPlayersForNewGame(new String[]{"Pirosak"}, new int[]{1},
                new String[]{"Anna, Dani"}, new int[]{2000});
        database.saveFlashAnswer(playerId("Pirosak"), drawQuestion(1));
        assertEquals("Anna, Béla, Dani", database.selectTeamMembers("Pirosak", true));
    }

    @Test
    public void everyThirdFlashQuestionInARowGivesABonus() {
        startGame("Anna", "Béla");
        int anna = playerId("Anna");
        assertEquals(1, database.saveFlashAnswer(anna, drawQuestion(1), -1, true));
        assertEquals(1, database.saveFlashAnswer(anna, drawQuestion(1), -1, true));
        assertEquals(2, database.saveFlashAnswer(anna, drawQuestion(1), -1, true));
        // the 4th is not a new streak
        assertEquals(1, database.saveFlashAnswer(anna, drawQuestion(1), -1, true));
        assertEquals(5, points("Anna"));
        // without the bonus only the statistics count the streak
        assertEquals(1, database.saveFlashAnswer(anna, drawQuestion(1), -1, false));
        assertEquals(1, database.saveFlashAnswer(anna, drawQuestion(1), -1, false));
        database.saveGameResult(true);
        Cursor players = database.selectFlashPlayerStatistics();
        assertTrue(players.moveToFirst());
        assertEquals("Anna", players.getString(0));
        assertEquals(2, players.getInt(4));
        players.close();
    }

    @Test
    public void anotherFirstOrNobodyBreaksTheFlashStreakButAskingDoesNot() {
        startGame("Anna", "Béla", "Cili");
        int anna = playerId("Anna");
        database.saveFlashAnswer(anna, drawQuestion(1), -1, true);
        database.saveFlashAnswer(anna, drawQuestion(1), -1, true);
        database.saveFlashAnswer(playerId("Béla"), drawQuestion(1), -1, true);
        database.saveFlashAnswer(anna, drawQuestion(1), -1, true);
        database.saveFlashAnswer(anna, drawQuestion(1), -1, true);
        database.saveFlashAnswer(0, drawQuestion(1), -1, true);
        database.saveFlashAnswer(anna, drawQuestion(1), -1, true);
        database.saveFlashAnswer(anna, drawQuestion(1), -1, true);
        // Anna asks, she does not get this one
        database.saveFlashAnswer(playerId("Béla"), drawQuestion(1), anna, true);
        assertEquals(2, database.saveFlashAnswer(anna, drawQuestion(1), -1, true));
    }

    @Test
    public void undoTakesBackTheFlashBonus() {
        startGame("Anna", "Béla");
        int anna = playerId("Anna");
        database.saveFlashAnswer(anna, drawQuestion(1), -1, true);
        database.saveFlashAnswer(anna, drawQuestion(1), -1, true);
        database.saveFlashAnswer(anna, drawQuestion(1), -1, true);
        assertEquals(4, points("Anna"));
        database.undoLastAnswer();
        assertEquals(2, points("Anna"));
        assertEquals(2, database.saveFlashAnswer(anna, drawQuestion(1), -1, true));
    }

    @Test
    public void aFlashStreakDoesNotGoOnInTheNextGame() {
        startGame("Anna", "Béla");
        int anna = playerId("Anna");
        database.saveFlashAnswer(anna, drawQuestion(1), -1, true);
        database.saveFlashAnswer(anna, drawQuestion(1), -1, true);
        database.resetScores(0);
        assertEquals(1, database.saveFlashAnswer(anna, drawQuestion(1), -1, true));
    }

    @Test
    public void theLongestFlashStreakIsARecord() {
        assertNull(database.selectLongestFlashStreak());
        startGame("Anna", "Béla");
        for (int i = 0; i < 3; i++) {
            database.saveFlashAnswer(playerId("Béla"), drawQuestion(1));
        }
        database.saveFlashAnswer(playerId("Anna"), drawQuestion(1));
        org.junit.Assert.assertArrayEquals(new String[]{"Béla", "3"}, database.selectLongestFlashStreak());
    }

    @Test
    public void theHighlightsOfTheGame() {
        startGame("Anna", "Béla");
        int anna = playerId("Anna");
        int bela = playerId("Béla");
        database.savePlayerAnswer(anna, drawQuestion(1), true, false, 900);
        database.savePlayerAnswer(bela, drawQuestion(1), true, false, 412);
        database.savePlayerAnswer(anna, drawQuestion(1), true, false, 1500);
        database.savePlayerAnswer(bela, drawQuestion(1), false, false, 0);
        List<String[]> highlights = database.selectGameHighlights();
        assertEquals(3, highlights.size());
        org.junit.Assert.assertArrayEquals(new String[]{"⚡ Leggyorsabb válasz", "Béla", "0,412 mp"}, highlights.get(0));
        org.junit.Assert.assertArrayEquals(new String[]{"🔥 Leghosszabb sorozat", "Anna", "2 találat"}, highlights.get(1));
        org.junit.Assert.assertArrayEquals(new String[]{"🎯 Legtöbb találat", "Anna", "2 találat"}, highlights.get(2));
        // a new game starts without highlights, the old game is only in the statistics
        database.resetScores(0);
        assertTrue(database.selectGameHighlights().isEmpty());
    }

    @Test
    public void theMostCorrectAnswersAreOnlyAHighlightWithoutATie() {
        startGame("Anna", "Béla");
        int anna = playerId("Anna");
        int bela = playerId("Béla");
        database.savePlayerAnswer(anna, drawQuestion(1), true);
        database.savePlayerAnswer(bela, drawQuestion(1), true);
        database.savePlayerAnswer(anna, drawQuestion(1), true);
        database.savePlayerAnswer(bela, drawQuestion(1), true);
        for (String[] highlight : database.selectGameHighlights()) {
            assertFalse(highlight[0].contains("Legtöbb találat"));
        }
    }

    @Test
    public void theFlashStreakOfTheGameIsAHighlight() {
        startGame("Anna", "Béla");
        database.saveFlashAnswer(playerId("Anna"), drawQuestion(1));
        database.saveFlashAnswer(playerId("Anna"), drawQuestion(1));
        List<String[]> highlights = database.selectGameHighlights();
        assertEquals(1, highlights.size());
        org.junit.Assert.assertArrayEquals(new String[]{"🔥 Leghosszabb villámsorozat", "Anna", "2 elsőként"}, highlights.get(0));
    }

    @Test
    public void undoTakesBackTheFlashStatistics() {
        startGame("Anna", "Béla");
        database.saveFlashAnswer(playerId("Anna"), drawQuestion(1));
        database.undoLastAnswer();
        Cursor players = database.selectFlashPlayerStatistics();
        assertEquals(0, players.getCount());
        players.close();
    }

    @Test
    public void flashStatisticsCanBeDeleted() {
        startGame("Anna", "Béla");
        database.saveFlashAnswer(playerId("Anna"), drawQuestion(1));
        database.saveGameResult(true);
        database.deleteStatistics();
        Cursor players = database.selectFlashPlayerStatistics();
        assertEquals(0, players.getCount());
        players.close();
    }

    @Test
    public void backupKeepsTheFlashStatistics() throws JSONException {
        startGame("Anna", "Béla");
        database.saveFlashAnswer(playerId("Anna"), drawQuestion(1));
        database.saveGameResult(true);

        String backup = database.exportJson();
        database.deleteStatistics();
        database.importJson(backup, true);

        Cursor players = database.selectFlashPlayerStatistics();
        assertTrue(players.moveToFirst());
        assertRow(players, "Anna", 1, 1, 1);
        players.close();
    }

    @Test
    public void backupKeepsTheTeams() throws JSONException {
        database.insertPlayersForNewGame(new String[]{"Pirosak", "Kékek"}, new int[]{1, 1},
                new String[]{"Anna", "Cili"}, new int[]{2000, 2000});
        database.savePlayerAnswer(nextPlayerId(), drawQuestion(1), true);
        database.savePlayerAnswer(nextPlayerId(), drawQuestion(1), false);
        database.saveGameResult();

        String backup = database.exportJson();
        database.deleteStatistics();
        database.importJson(backup, true);

        Cursor teams = database.selectTeamStatistics();
        assertTrue(teams.moveToFirst());
        assertEquals("Pirosak", teams.getString(0));
        assertEquals(1, teams.getInt(3));
        teams.close();
    }

    @Test
    public void backupWithoutTeamsCanBeRestored() throws JSONException {
        startGame("Anna");
        database.savePlayerAnswer(nextPlayerId(), drawQuestion(1), true);
        database.saveGameResult();
        // a backup of an older version has no team columns
        JSONObject backup = new JSONObject(database.exportJson());
        backup.put("version", 2);
        backup.getJSONArray("history").getJSONObject(0).remove("team");
        backup.getJSONArray("games").getJSONObject(0).remove("team");

        database.importJson(backup.toString(), true);

        Cursor players = database.selectPlayerStatistics();
        assertTrue(players.moveToFirst());
        assertEquals("Anna", players.getString(0));
        assertEquals(1, players.getInt(3));
        players.close();
    }

    //
    // PLAYERS ASK EACH OTHER
    //

    @Test
    public void theLastPlayerAsksTheFirstRoundThenTheOneBefore() {
        startGame("Anna", "Béla", "Cili");
        // 1st round: Cili asks everybody and answers last, asked by Béla
        assertTurn("Anna", "Cili", 0);
        assertTurn("Béla", "Cili", 0);
        assertTurn("Cili", "Béla", 0);
        // 2nd round: Béla asks everybody and answers last, asked by Anna
        assertTurn("Anna", "Béla", 1);
        assertTurn("Cili", "Béla", 1);
        assertTurn("Béla", "Anna", 1);
        // 3rd round: Anna
        assertTurn("Béla", "Anna", 2);
        assertTurn("Cili", "Anna", 2);
        assertTurn("Anna", "Cili", 2);
    }

    // the next player has to be the given one, asked by the given asker. Answers the question.
    private void assertTurn(String player, String asker, int round) {
        Cursor next = database.selectNextPlayer(true);
        assertTrue(next.moveToFirst());
        assertEquals(player, next.getString(1));
        int playerId = next.getInt(0);
        next.close();
        org.junit.Assert.assertArrayEquals(new String[]{asker, ""}, database.selectAsker(playerId, round));
        database.savePlayerAnswer(playerId, drawQuestion(1), true);
    }

    @Test
    public void nobodyAsksTheOnlyPlayer() {
        startGame("Anna");
        assertNull(database.selectAsker(nextPlayerId(), 0));
    }

    @Test
    public void everyTeamMemberAnswersInARound() {
        database.insertPlayersForNewGame(new String[]{"Pirosak", "Kékek"}, new int[]{1, 1},
                new String[]{"Anna, Béla", "Cili, Dani"}, new int[]{2000, 2000});
        assertEquals(2, database.answersPerRound());
        // with a game master the teams take turns
        assertEquals("Pirosak", answerNext(false));
        assertEquals("Kékek", answerNext(false));
        assertEquals("Pirosak", answerNext(false));
        assertEquals("Kékek", answerNext(false));
        int[] answeredRange = database.selectActiveAnsweredRange();
        assertEquals(2, answeredRange[0]);
        assertEquals(2, answeredRange[1]);
    }

    @Test
    public void oneMemberOfTheAskerTeamAsksTheWholeRound() {
        database.insertPlayersForNewGame(new String[]{"Pirosak", "Kékek"}, new int[]{1, 1},
                new String[]{"Anna, Béla", "Cili, Dani"}, new int[]{2000, 2000});
        // 1st round: Cili asks both Pirosak, then Kékek answer, asked by Anna
        assertTeamTurn("Pirosak", "Cili", "Kékek");
        assertTeamTurn("Pirosak", "Cili", "Kékek");
        assertTeamTurn("Kékek", "Anna", "Pirosak");
        assertTeamTurn("Kékek", "Anna", "Pirosak");
        // 2nd round: Anna goes on asking Kékek, then Pirosak answer, asked by Dani
        assertTeamTurn("Kékek", "Anna", "Pirosak");
        assertTeamTurn("Kékek", "Anna", "Pirosak");
        assertTeamTurn("Pirosak", "Dani", "Kékek");
        assertTeamTurn("Pirosak", "Dani", "Kékek");
        // 3rd round: Dani asks, then Béla
        assertTeamTurn("Pirosak", "Dani", "Kékek");
        assertTeamTurn("Pirosak", "Dani", "Kékek");
        assertTeamTurn("Kékek", "Béla", "Pirosak");
    }

    // the next team has to be the given one, asked by the given member of the given team. Answers the question.
    private void assertTeamTurn(String team, String asker, String askerTeam) {
        Cursor next = database.selectNextPlayer(true);
        assertTrue(next.moveToFirst());
        assertEquals(team, next.getString(1));
        int playerId = next.getInt(0);
        int answered = next.getInt(2);
        next.close();
        org.junit.Assert.assertArrayEquals(new String[]{asker, askerTeam}, database.selectAsker(playerId, answered));
        database.savePlayerAnswer(playerId, drawQuestion(1), true);
    }

    private String answerNext(boolean playersAsk) {
        Cursor next = database.selectNextPlayer(playersAsk);
        assertTrue(next.moveToFirst());
        String name = next.getString(1);
        int playerId = next.getInt(0);
        next.close();
        database.savePlayerAnswer(playerId, drawQuestion(1), true);
        return name;
    }

    //
    // STREAK BONUS
    //

    @Test
    public void everyThirdCorrectAnswerInARowGivesABonus() {
        startGame("Anna");
        int anna = nextPlayerId();
        int question = drawQuestion(1);
        assertEquals(1, database.savePlayerAnswer(anna, question, true, true));
        assertEquals(1, database.savePlayerAnswer(anna, question, true, true));
        assertEquals(2, database.savePlayerAnswer(anna, question, true, true));
        assertEquals(1, database.savePlayerAnswer(anna, question, true, true));
        assertEquals(1, database.savePlayerAnswer(anna, question, true, true));
        assertEquals(2, database.savePlayerAnswer(anna, question, true, true));
        assertEquals(8, points("Anna"));
        // the statistics count answers, not points
        assertArrayEquals(new int[]{0, 6, 6}, database.selectTotals());
    }

    @Test
    public void lateAnswerBreaksTheStreak() {
        startGame("Anna");
        int anna = nextPlayerId();
        int question = drawQuestion(1);
        database.savePlayerAnswer(anna, question, true, true);
        database.savePlayerAnswer(anna, question, true, true);
        assertEquals(0, database.savePlayerAnswer(anna, question, false, true));
        assertEquals(1, database.savePlayerAnswer(anna, question, true, true));
        assertEquals(1, database.savePlayerAnswer(anna, question, true, true));
        assertEquals(2, database.savePlayerAnswer(anna, question, true, true));
    }

    @Test
    public void streakIsCountedPerPlayer() {
        startGame("Anna", "Béla");
        int question = drawQuestion(1);
        int anna = nextPlayerId();
        database.savePlayerAnswer(anna, question, true, true);
        int bela = nextPlayerId();
        database.savePlayerAnswer(bela, question, false, true);
        database.savePlayerAnswer(anna, question, true, true);
        database.savePlayerAnswer(bela, question, true, true);
        assertEquals(2, database.savePlayerAnswer(anna, question, true, true));
    }

    @Test
    public void theStreaksAreInTheStatistics() {
        // Anna: 4 in a row, Késő, 3 in a row: 2 streaks, the 4th is not a new one
        startGame("Anna");
        int anna = nextPlayerId();
        boolean[] answers = {true, true, true, true, false, true, true, true};
        for (boolean success : answers) {
            database.savePlayerAnswer(anna, drawQuestion(1), success, false);
        }
        Cursor players = database.selectPlayerStatistics();
        assertTrue(players.moveToFirst());
        assertEquals(2, players.getInt(4));
        players.close();
    }

    @Test
    public void theStreaksOfATeamAreTheTeamAnswersInARow() {
        // Pirosak: Anna, Béla, Anna correct one after the other: a streak of the team, not of a person
        database.insertPlayersForNewGame(new String[]{"Pirosak", "Kékek"}, new int[]{1, 1},
                new String[]{"Anna, Béla", "Cili"}, new int[]{2000, 2000});
        int pirosak = playerId("Pirosak");
        for (int i = 0; i < 3; i++) {
            database.savePlayerAnswer(pirosak, drawQuestion(1), true, false);
        }
        Cursor teams = database.selectTeamStatistics();
        assertTrue(teams.moveToFirst());
        assertEquals("Pirosak", teams.getString(0));
        assertEquals(1, teams.getInt(4));
        teams.close();
        Cursor players = database.selectPlayerStatistics();
        while (players.moveToNext()) {
            assertEquals(players.getString(0), 0, players.getInt(4));
        }
        players.close();
    }

    @Test
    public void undoTakesBackTheBonus() {
        startGame("Anna");
        int anna = nextPlayerId();
        int question = drawQuestion(1);
        database.savePlayerAnswer(anna, question, true, true);
        database.savePlayerAnswer(anna, question, true, true);
        database.savePlayerAnswer(anna, question, true, true);
        assertEquals(4, points("Anna"));

        database.undoLastAnswer();

        assertEquals(2, points("Anna"));
        // answered again, the bonus comes again
        assertEquals(2, database.savePlayerAnswer(anna, question, true, true));
    }

    @Test
    public void noBonusWhenTurnedOff() {
        startGame("Anna");
        int anna = nextPlayerId();
        int question = drawQuestion(1);
        for (int i = 0; i < 3; i++) {
            assertEquals(1, database.savePlayerAnswer(anna, question, true, false));
        }
        assertEquals(3, points("Anna"));
    }

    //
    // TIME TO ANSWER
    //

    @Test
    public void everyPlayerHasTheirOwnTime() {
        database.insertPlayersForNewGame(new String[]{"Kicsi", "Nagy"}, new int[]{1, 2},
                new String[]{"", ""}, new int[]{4000, 1500});

        List<Database.Player> players = database.selectPlayers();
        assertEquals(4000, players.get(0).answerMs);
        assertEquals(1500, players.get(1).answerMs);

        Cursor next = database.selectNextPlayer();
        assertTrue(next.moveToFirst());
        assertEquals("Kicsi", next.getString(1));
        assertEquals(4000, next.getInt(4));
        next.close();
    }

    @Test
    public void playersWithoutTimeGetTwoSeconds() {
        startGame("Anna");
        Cursor next = database.selectNextPlayer();
        assertTrue(next.moveToFirst());
        assertEquals(2000, next.getInt(4));
        next.close();
    }

    @Test
    public void secondsAreShownTheHungarianWay() {
        assertEquals("2 mp", PlayersActivity.formatSeconds(2000));
        assertEquals("1,5 mp", PlayersActivity.formatSeconds(1500));
        assertEquals("2,5 mp", PlayersActivity.formatSeconds(2500));
    }

    //
    // UPGRADE
    //

    @Test
    public void upgradeFromVersion6KeepsDataAndAddsColumns() {
        database.close();
        context.deleteDatabase(Database.DATABASE_NAME);
        SQLiteDatabase old = SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(Database.DATABASE_NAME), null);
        old.execSQL("CREATE TABLE questions(id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, topic INTEGER NOT NULL, question VARCHAR(350) NOT NULL, answer VARCHAR(200) NOT NULL, used INTEGER DEFAULT 0)");
        old.execSQL("CREATE TABLE players(id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name VARCHAR(200), topic INTEGER DEFAULT 2, answered INTEGER DEFAULT 0, points INTEGER DEFAULT 0, active INTEGER DEFAULT 1)");
        old.execSQL("CREATE TABLE answers(id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, player_id INTEGER NOT NULL, question_id INTEGER NOT NULL, points INTEGER NOT NULL, deactivated TEXT DEFAULT '', history_id INTEGER DEFAULT 0)");
        old.execSQL("CREATE TABLE history(id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, player_name VARCHAR(200) NOT NULL, topic INTEGER NOT NULL, question_id INTEGER NOT NULL, success INTEGER NOT NULL, played_at INTEGER NOT NULL)");
        old.execSQL("CREATE TABLE games(id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, winner VARCHAR(200) NOT NULL, played_at INTEGER NOT NULL)");
        old.execSQL("CREATE TABLE question_topics(question_id INTEGER NOT NULL, topic INTEGER NOT NULL, PRIMARY KEY (question_id, topic))");
        old.execSQL("INSERT INTO questions(id, topic, question, answer) VALUES (1, 9, 'Régi saját kérdés?', 'Régi válasz')");
        old.execSQL("INSERT INTO question_topics(question_id, topic) VALUES (1, 9)");
        old.execSQL("INSERT INTO players(name, topic) VALUES ('Anna', 1)");
        old.setVersion(6);
        old.close();

        database = new Database(context);

        assertFalse(database.isQuestionFlagged(1));
        database.setQuestionFlagged(1, true);
        assertTrue(database.isQuestionFlagged(1));
        List<Database.Player> players = database.selectPlayers();
        assertEquals("Anna", players.get(0).name);
        assertTrue(players.get(0).members.isEmpty());
        assertEquals(Database.DEFAULT_ANSWER_MS, players.get(0).answerMs);
    }

    @Test
    public void upgradeFromVersion9AddsFlashPassAndRecords() {
        // a fresh database is version 11, an older one gets the columns: they work after the upgrade
        database.close();
        context.deleteDatabase(Database.DATABASE_NAME);
        SQLiteDatabase old = SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(Database.DATABASE_NAME), null);
        old.execSQL("CREATE TABLE questions(id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, topic INTEGER NOT NULL, question VARCHAR(350) NOT NULL, answer VARCHAR(200) NOT NULL, used INTEGER DEFAULT 0, flagged INTEGER DEFAULT 0)");
        old.execSQL("CREATE TABLE players(id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name VARCHAR(200), topic INTEGER DEFAULT 2, answered INTEGER DEFAULT 0, points INTEGER DEFAULT 0, active INTEGER DEFAULT 1, members TEXT DEFAULT '', answer_ms INTEGER DEFAULT 2000)");
        old.execSQL("CREATE TABLE answers(id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, player_id INTEGER NOT NULL, question_id INTEGER NOT NULL, points INTEGER NOT NULL, deactivated TEXT DEFAULT '', history_id INTEGER DEFAULT 0)");
        old.execSQL("CREATE TABLE history(id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, player_name VARCHAR(200) NOT NULL, topic INTEGER NOT NULL, question_id INTEGER NOT NULL, success INTEGER NOT NULL, played_at INTEGER NOT NULL, team VARCHAR(200) DEFAULT '')");
        old.execSQL("CREATE TABLE games(id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, winner VARCHAR(200) NOT NULL, played_at INTEGER NOT NULL, team INTEGER DEFAULT 0)");
        old.execSQL("CREATE TABLE question_topics(question_id INTEGER NOT NULL, topic INTEGER NOT NULL, PRIMARY KEY (question_id, topic))");
        old.execSQL("CREATE TABLE team_members(player_id INTEGER NOT NULL, position INTEGER NOT NULL, name VARCHAR(200) NOT NULL, topic INTEGER NOT NULL, answer_ms INTEGER NOT NULL, PRIMARY KEY (player_id, position))");
        old.execSQL("INSERT INTO history(player_name, topic, question_id, success, played_at) VALUES ('Anna', 1, 1, 1, 0)");
        old.setVersion(9);
        old.close();

        database = new Database(context);

        // the old answers have no streak and time
        assertNull(database.selectLongestStreak());
        startGame("Anna");
        database.resetScores(1);
        int anna = nextPlayerId();
        // the old database has no questions, any id will do
        assertTrue(database.usePass(anna, 1));
        database.saveFlashAnswer(anna, 2);
        assertEquals(1, points("Anna"));
    }

    @Test
    public void upgradeFromVersion14AddsTheTieBreakOfTheFlashGames() {
        startGame("Anna", "Béla");
        database.saveFlashAnswer(playerId("Anna"), drawQuestion(1));
        SQLiteDatabase db = database.getWritableDatabase();
        removeVersion15Schema(db);
        db.setVersion(14);
        database.close();

        database = new Database(context);
        // the game goes on, it is not in a tie-break
        assertFalse(database.isTieBreak());
        assertEquals(1, points("Anna"));
        database.startTieBreak();
        assertTrue(database.isTieBreak());
    }

    @Test
    public void upgradeFromVersion10AddsTheNewQuestionsAndGivesFelnottTheSportFoldrajzTortenelemAndTudomanyQuestions() {
        database.saveQuestion(-1, new int[]{4}, "Saját sport kérdés?", "Igen");
        int own = findQuestionId("Saját sport kérdés?");
        SQLiteDatabase db = database.getWritableDatabase();
        // a version 10 database: the Felnőtt has only its own questions, and the new questions are not there
        db.execSQL("DELETE FROM question_topics WHERE topic = 2 AND question_id IN (SELECT question_id FROM question_topics WHERE topic IN (4, 5, 6, 7))");
        removeVersion12Schema(db);
        database.deleteQuestion(findQuestionId("Hogy hívják a kutya kicsinyét?"));
        // an old question that was linked to the Gyerek in version 11
        int strauss = findQuestionId("Melyik a legnagyobb madár?");
        db.execSQL("DELETE FROM question_topics WHERE topic = 1 AND question_id = " + strauss);
        // an old question that was deleted on the phone
        database.deleteQuestion(findQuestionId("Mi a víz kémiai képlete?"));
        // an old question as it was in version 10
        db.execSQL("UPDATE questions SET question = 'Hány színe van a szivárványnak?', answer = '7' WHERE question = 'Milyen színű a szivárvány legkülső sávja?'");
        db.setVersion(10);
        database.close();

        database = new Database(context);
        // the deleted Felnőtt question is missing, the own Sport question is there
        assertEquals(FILE_QUESTIONS[1], countQuestions(2));
        assertArrayEquals(new int[]{2, 4}, database.selectQuestionTopics(own));
        assertEquals(FILE_QUESTIONS[3] + 1, countQuestions(4));
        assertArrayEquals(new int[]{1}, database.selectQuestionTopics(findQuestionId("Hogy hívják a kutya kicsinyét?")));
        assertArrayEquals(new int[]{1, 2, 7}, database.selectQuestionTopics(strauss));
        // the deleted question does not come back
        assertFalse(questionExists("Mi a víz kémiai képlete?"));
        // the reworded question gets its new answer
        assertFalse(questionExists("Hány színe van a szivárványnak?"));
        Cursor rainbow = database.getReadableDatabase().rawQuery(
                "SELECT answer FROM questions WHERE question = 'Milyen színű a szivárvány legkülső sávja?'", null);
        assertTrue(rainbow.moveToFirst());
        assertEquals("Piros", rainbow.getString(0));
        rainbow.close();
    }

    @Test
    public void upgradeFromVersion12KeepsTheFlashStatisticsAndAddsTheMembers() {
        startGame("Anna", "Béla");
        database.saveFlashAnswer(playerId("Anna"), drawQuestion(1));
        database.saveGameResult(true);
        SQLiteDatabase db = database.getWritableDatabase();
        // a version 12 database: flash_history without members
        db.execSQL("ALTER TABLE flash_history RENAME TO old_flash_history");
        db.execSQL("CREATE TABLE flash_history(id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, flash_id INTEGER NOT NULL, name VARCHAR(200) NOT NULL, team INTEGER NOT NULL, question_id INTEGER NOT NULL, success INTEGER NOT NULL, played_at INTEGER NOT NULL)");
        db.execSQL("INSERT INTO flash_history(id, flash_id, name, team, question_id, success, played_at) "
                + "SELECT id, flash_id, name, team, question_id, success, played_at FROM old_flash_history");
        db.execSQL("DROP TABLE old_flash_history");
        removeVersion15Schema(db);
        db.setVersion(12);
        database.close();

        database = new Database(context);
        Cursor flash = database.selectFlashPlayerStatistics();
        assertTrue(flash.moveToFirst());
        assertRow(flash, "Anna", 1, 1, 1);
        flash.close();
        database.insertPlayersForNewGame(new String[]{"Pirosak", "Kékek"}, new int[]{1, 1},
                new String[]{"Anna, Béla", "Cili"}, new int[]{2000, 2000});
        database.saveFlashAnswer(playerId("Pirosak"), drawQuestion(1));
        assertEquals("Anna, Béla", database.selectTeamMembers("Pirosak", true));
    }

    @Test
    public void upgradeFromVersion11AddsTheFlashStatistics() {
        startGame("Anna");
        database.savePlayerAnswer(nextPlayerId(), drawQuestion(1), true);
        database.saveGameResult();
        SQLiteDatabase db = database.getWritableDatabase();
        removeVersion12Schema(db);
        db.setVersion(11);
        database.close();

        database = new Database(context);
        // the old win counts as a standard game
        Cursor players = database.selectPlayerStatistics();
        assertTrue(players.moveToFirst());
        assertRow(players, "Anna", 1, 1, 1);
        players.close();
        startGame("Anna", "Béla");
        database.saveFlashAnswer(playerId("Anna"), drawQuestion(1));
        database.saveGameResult(true);
        Cursor flash = database.selectFlashPlayerStatistics();
        assertTrue(flash.moveToFirst());
        assertRow(flash, "Anna", 1, 1, 1);
        flash.close();
    }

    @Test
    public void upgradeFromVersion8MovesTheMembersAndKeepsTheStatistics() {
        database.close();
        context.deleteDatabase(Database.DATABASE_NAME);
        SQLiteDatabase old = SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(Database.DATABASE_NAME), null);
        old.execSQL("CREATE TABLE questions(id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, topic INTEGER NOT NULL, question VARCHAR(350) NOT NULL, answer VARCHAR(200) NOT NULL, used INTEGER DEFAULT 0, flagged INTEGER DEFAULT 0)");
        old.execSQL("CREATE TABLE players(id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name VARCHAR(200), topic INTEGER DEFAULT 2, answered INTEGER DEFAULT 0, points INTEGER DEFAULT 0, active INTEGER DEFAULT 1, members TEXT DEFAULT '', answer_ms INTEGER DEFAULT 2000)");
        old.execSQL("CREATE TABLE answers(id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, player_id INTEGER NOT NULL, question_id INTEGER NOT NULL, points INTEGER NOT NULL, deactivated TEXT DEFAULT '', history_id INTEGER DEFAULT 0)");
        old.execSQL("CREATE TABLE history(id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, player_name VARCHAR(200) NOT NULL, topic INTEGER NOT NULL, question_id INTEGER NOT NULL, success INTEGER NOT NULL, played_at INTEGER NOT NULL)");
        old.execSQL("CREATE TABLE games(id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, winner VARCHAR(200) NOT NULL, played_at INTEGER NOT NULL)");
        old.execSQL("CREATE TABLE question_topics(question_id INTEGER NOT NULL, topic INTEGER NOT NULL, PRIMARY KEY (question_id, topic))");
        old.execSQL("INSERT INTO players(name, topic, members, answer_ms) VALUES ('Pirosak', 3, 'Anna, Béla', 4000)");
        old.execSQL("INSERT INTO history(player_name, topic, question_id, success, played_at) VALUES ('Anna', 1, 1, 1, 0)");
        old.execSQL("INSERT INTO games(winner, played_at) VALUES ('Anna', 0)");
        old.setVersion(8);
        old.close();

        database = new Database(context);

        List<Database.Player> players = database.selectPlayers();
        assertEquals(2, players.get(0).members.size());
        Database.Member bela = players.get(0).members.get(1);
        assertEquals("Béla", bela.name);
        assertEquals(3, bela.topic);
        assertEquals(4000, bela.answerMs);
        Cursor statistics = database.selectPlayerStatistics();
        assertTrue(statistics.moveToFirst());
        assertEquals("Anna", statistics.getString(0));
        assertEquals(1, statistics.getInt(3));
        statistics.close();
    }

    //
    // FLASH ROUND
    //

    @Test
    public void theFirstInAFlashRoundGetsAPointButNoTurn() {
        startGame("Anna", "Béla");
        int anna = nextPlayerId();
        database.saveFlashAnswer(anna, drawQuestion(1));
        assertEquals(1, points("Anna"));
        // it was not Anna's turn, she is still next
        assertEquals(anna, nextPlayerId());
        assertEquals(0, database.selectActiveAnsweredRange()[1]);
        // not in the statistics
        assertEquals(0, database.selectTotals()[1]);
        assertEquals(Database.FLASH, database.selectLastAnswerKind());
    }

    @Test
    public void aFlashRoundCanBeUndone() {
        startGame("Anna", "Béla");
        int anna = nextPlayerId();
        int question = drawQuestion(1);
        database.saveFlashAnswer(anna, question);
        assertEquals(question, database.undoLastAnswer());
        assertEquals(0, points("Anna"));
        assertEquals(anna, nextPlayerId());
        // nobody answered in time
        database.saveFlashAnswer(0, question);
        assertEquals(question, database.undoLastAnswer());
        assertEquals(-1, database.selectLastAnswerKind());
    }

    @Test
    public void aFlashPointDoesNotCountForTheStreakBonus() {
        startGame("Anna");
        int anna = nextPlayerId();
        assertEquals(1, database.savePlayerAnswer(anna, drawQuestion(1), true, true));
        assertEquals(1, database.savePlayerAnswer(anna, drawQuestion(1), true, true));
        database.saveFlashAnswer(anna, drawQuestion(1));
        // the 3rd Siker in a row
        assertEquals(2, database.savePlayerAnswer(anna, drawQuestion(1), true, true));
    }

    @Test
    public void aFlashQuestionIsFromTheLevelOfAnActivePlayer() {
        database.insertPlayersForNewGame(List.of(team("Pirosak", new Database.Member("Anna", 4, 2000))));
        assertEquals(4, database.selectRandomActiveTopic());
    }

    @Test
    public void inAFlashOnlyGameThePhoneGoesOnWithEveryQuestion() {
        startGame("Anna", "Béla", "Cili");
        assertEquals(0, database.countFlashAnswers());
        // backwards from the last player, every player asks once in a round
        String[] askers = {"Cili", "Béla", "Anna", "Cili"};
        for (int question = 0; question < askers.length; question++) {
            String[] asker = database.selectFlashAsker(question);
            assertEquals(askers[question], asker[0]);
            assertEquals("", asker[1]);
        }
        int anna = nextPlayerId();
        database.saveFlashAnswer(anna, drawQuestion(1));
        database.saveFlashAnswer(0, drawQuestion(1));
        assertEquals(2, database.countFlashAnswers());
        database.undoLastAnswer();
        assertEquals(1, database.countFlashAnswers());
    }

    @Test
    public void inAFlashOnlyTeamGameTheMembersTakeTurnsAsking() {
        database.insertPlayersForNewGame(new String[]{"Pirosak", "Kékek"}, new int[]{1, 1},
                new String[]{"Anna, Béla", "Cili, Dani"}, new int[]{2000, 2000});
        org.junit.Assert.assertArrayEquals(new String[]{"Cili", "Kékek"}, java.util.Arrays.copyOf(database.selectFlashAsker(0), 2));
        org.junit.Assert.assertArrayEquals(new String[]{"Anna", "Pirosak"}, java.util.Arrays.copyOf(database.selectFlashAsker(1), 2));
        org.junit.Assert.assertArrayEquals(new String[]{"Dani", "Kékek"}, java.util.Arrays.copyOf(database.selectFlashAsker(2), 2));
        // the id of the team, so its button can be turned off
        assertEquals(String.valueOf(nextPlayerId()), database.selectFlashAsker(1)[2]);
    }

    @Test
    public void nobodyHoldsThePhoneForTheOnlyPlayer() {
        startGame("Anna");
        assertNull(database.selectFlashAsker(0));
    }

    //
    // PASS
    //

    @Test
    public void everybodyGetsTheirPassesATeamForEveryMember() {
        database.insertPlayersForNewGame(new String[]{"Pirosak", "Anna"}, new int[]{1, 1},
                new String[]{"Béla, Cili", ""}, new int[]{2000, 2000});
        database.resetScores(2);
        int pirosak = nextPlayerId();
        assertEquals(4, database.selectPassesLeft(pirosak));
        database.savePlayerAnswer(pirosak, drawQuestion(1), true);
        assertEquals(2, database.selectPassesLeft(nextPlayerId()));
    }

    @Test
    public void aPassGivesAnotherQuestionWithoutATurnAndCanBeUndone() {
        startGame("Anna", "Béla");
        database.resetScores(1);
        int anna = nextPlayerId();
        int question = drawQuestion(1);
        assertTrue(database.usePass(anna, question));
        assertEquals(0, database.selectPassesLeft(anna));
        assertEquals(anna, nextPlayerId());
        // no pass left
        assertFalse(database.usePass(anna, drawQuestion(1)));
        assertEquals(Database.PASS, database.selectLastAnswerKind());
        assertEquals(question, database.undoLastAnswer());
        assertEquals(1, database.selectPassesLeft(anna));
        assertEquals(0, points("Anna"));
    }

    @Test
    public void noPassesUnlessTheyAreOn() {
        startGame("Anna");
        database.resetScores();
        assertFalse(database.usePass(nextPlayerId(), drawQuestion(1)));
    }

    //
    // PLAYING UNTIL THE TARGET POINTS
    //

    @Test
    public void theMostPointsOfTheActivePlayers() {
        startGame("Anna", "Béla");
        assertEquals(0, database.selectMostActivePoints());
        database.savePlayerAnswer(nextPlayerId(), drawQuestion(1), true);
        database.savePlayerAnswer(nextPlayerId(), drawQuestion(1), false);
        assertEquals(1, database.selectMostActivePoints());
        assertFalse(database.hasInactivePlayers());
        assertEquals(1, database.keepLeadersActive());
        assertTrue(database.hasInactivePlayers());
    }

    //
    // RECORDS
    //

    @Test
    public void noRecordsWithoutGames() {
        assertNull(database.selectLongestStreak());
        assertNull(database.selectFastestAnswer());
        assertNull(database.selectMostWinsInARow());
    }

    @Test
    public void theLongestStreakOfAPersonAlsoInATeam() {
        database.insertPlayersForNewGame(new String[]{"Pirosak"}, new int[]{1},
                new String[]{"Anna, Béla"}, new int[]{2000});
        int pirosak = nextPlayerId();
        // Anna ✓, Béla ✗, Anna ✓, Béla ✓, Anna ✓: Anna has 3 in a row, her team-mate's miss does not break it
        database.savePlayerAnswer(pirosak, drawQuestion(1), true);
        database.savePlayerAnswer(pirosak, drawQuestion(1), false);
        database.savePlayerAnswer(pirosak, drawQuestion(1), true);
        database.savePlayerAnswer(pirosak, drawQuestion(1), true);
        database.savePlayerAnswer(pirosak, drawQuestion(1), true);
        org.junit.Assert.assertArrayEquals(new String[]{"Anna", "3"}, database.selectLongestStreak());
        // an undo takes it back
        database.undoLastAnswer();
        org.junit.Assert.assertArrayEquals(new String[]{"Anna", "2"}, database.selectLongestStreak());
    }

    @Test
    public void aStreakDoesNotGoOnInTheNextGame() {
        startGame("Anna");
        database.savePlayerAnswer(nextPlayerId(), drawQuestion(1), true);
        database.resetScores();
        database.savePlayerAnswer(nextPlayerId(), drawQuestion(1), true);
        org.junit.Assert.assertArrayEquals(new String[]{"Anna", "1"}, database.selectLongestStreak());
    }

    @Test
    public void theFastestCorrectAnswer() {
        startGame("Anna", "Béla");
        database.savePlayerAnswer(nextPlayerId(), drawQuestion(1), true, false, 900);
        database.savePlayerAnswer(nextPlayerId(), drawQuestion(1), true, false, 450);
        // a miss and an unknown time do not count
        database.savePlayerAnswer(nextPlayerId(), drawQuestion(1), false, false, 100);
        database.savePlayerAnswer(nextPlayerId(), drawQuestion(1), true);
        org.junit.Assert.assertArrayEquals(new String[]{"Béla", "450"}, database.selectFastestAnswer());
    }

    @Test
    public void theMostWinsInARow() {
        String[] winners = {"Anna", "Béla", "Béla", "Anna", "Béla", "Béla", "Béla"};
        for (String winner : winners) {
            startGame(winner);
            database.saveGameResult();
        }
        org.junit.Assert.assertArrayEquals(new String[]{"Béla", "3"}, database.selectMostWinsInARow());
    }

    @Test
    public void backupKeepsTheRecords() throws JSONException {
        startGame("Anna");
        database.savePlayerAnswer(nextPlayerId(), drawQuestion(1), true, false, 700);
        String backup = database.exportJson();
        database.deleteStatistics();
        database.importJson(backup, true);
        org.junit.Assert.assertArrayEquals(new String[]{"Anna", "700"}, database.selectFastestAnswer());
        org.junit.Assert.assertArrayEquals(new String[]{"Anna", "1"}, database.selectLongestStreak());
    }

    //
    // HELPERS
    //

    private void startGame(String... names) {
        int[] topics = new int[names.length];
        java.util.Arrays.fill(topics, 1);
        database.insertPlayersForNewGame(names, topics);
    }

    private static Database.Player team(String name, Database.Member... members) {
        Database.Player team = new Database.Player(name, members[0].topic, members[0].answerMs);
        team.members.addAll(List.of(members));
        return team;
    }

    private int points(String name) {
        Cursor cursor = database.getReadableDatabase().rawQuery(
                "SELECT points FROM " + Database.TABLE_PLAYERS + " WHERE name = ?", new String[]{name});
        assertTrue(name, cursor.moveToFirst());
        int points = cursor.getInt(0);
        cursor.close();
        return points;
    }

    // as before version 12: no flash statistics, games without flash_only, history without team_streak
    private static void removeVersion12Schema(SQLiteDatabase db) {
        removeVersion15Schema(db);
        db.execSQL("DROP TABLE flash_history");
        db.execSQL("ALTER TABLE history RENAME TO old_history");
        db.execSQL("CREATE TABLE history(id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, player_name VARCHAR(200) NOT NULL, topic INTEGER NOT NULL, question_id INTEGER NOT NULL, success INTEGER NOT NULL, played_at INTEGER NOT NULL, team VARCHAR(200) DEFAULT '', streak INTEGER DEFAULT 0, elapsed_ms INTEGER DEFAULT 0)");
        db.execSQL("INSERT INTO history(id, player_name, topic, question_id, success, played_at, team, streak, elapsed_ms) "
                + "SELECT id, player_name, topic, question_id, success, played_at, team, streak, elapsed_ms FROM old_history");
        db.execSQL("DROP TABLE old_history");
        db.execSQL("ALTER TABLE games RENAME TO old_games");
        db.execSQL("CREATE TABLE games(id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, winner VARCHAR(200) NOT NULL, played_at INTEGER NOT NULL, team INTEGER DEFAULT 0)");
        db.execSQL("INSERT INTO games(id, winner, played_at, team) SELECT id, winner, played_at, team FROM old_games");
        db.execSQL("DROP TABLE old_games");
    }

    private static void removeVersion15Schema(SQLiteDatabase db) {
        db.execSQL("ALTER TABLE answers RENAME TO old_answers");
        db.execSQL("CREATE TABLE answers(id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, player_id INTEGER NOT NULL, question_id INTEGER NOT NULL, points INTEGER NOT NULL, deactivated TEXT DEFAULT '', history_id INTEGER DEFAULT 0, kind INTEGER DEFAULT 0)");
        db.execSQL("INSERT INTO answers(id, player_id, question_id, points, deactivated, history_id, kind) "
                + "SELECT id, player_id, question_id, points, deactivated, history_id, kind FROM old_answers");
        db.execSQL("DROP TABLE old_answers");
    }

    private int playerId(String name) {
        Cursor cursor = database.getReadableDatabase().rawQuery(
                "SELECT id FROM " + Database.TABLE_PLAYERS + " WHERE name = ?", new String[]{name});
        assertTrue(name, cursor.moveToFirst());
        int id = cursor.getInt(0);
        cursor.close();
        return id;
    }

    // a row of the statistics: name, questions, successful, wins
    private static void assertRow(Cursor row, String name, int questions, int successful, int wins) {
        assertEquals(name, row.getString(0));
        assertEquals(name, questions, row.getInt(1));
        assertEquals(name, successful, row.getInt(2));
        assertEquals(name, wins, row.getInt(3));
    }

    private int nextPlayerId() {
        Cursor player = database.selectNextPlayer();
        assertTrue(player.moveToFirst());
        int id = player.getInt(0);
        player.close();
        return id;
    }

    private int drawQuestion(int topic) {
        Cursor question = database.selectRandomQuestion(topic);
        assertTrue(question.moveToFirst());
        int id = question.getInt(0);
        question.close();
        database.markQuestionUsed(id);
        return id;
    }

    private int addTestQuestion(String question, String answer) {
        database.saveQuestion(-1, new int[]{TEST_TOPIC}, question, answer);
        Cursor questions = database.selectQuestions(TEST_TOPIC);
        assertTrue(questions.moveToFirst());
        int id = questions.getInt(0);
        questions.close();
        return id;
    }

    private int findQuestionId(String question) {
        Cursor cursor = database.getReadableDatabase().rawQuery(
                "SELECT id FROM " + Database.TABLE_QUESTIONS + " WHERE question = ?", new String[]{question});
        assertTrue(question, cursor.moveToFirst());
        int id = cursor.getInt(0);
        cursor.close();
        return id;
    }

    private boolean questionExists(String question) {
        Cursor cursor = database.getReadableDatabase().rawQuery(
                "SELECT id FROM " + Database.TABLE_QUESTIONS + " WHERE question = ?", new String[]{question});
        boolean exists = cursor.moveToFirst();
        cursor.close();
        return exists;
    }

    private int countAllQuestions() {
        Cursor cursor = database.getReadableDatabase().rawQuery("SELECT COUNT(*) FROM " + Database.TABLE_QUESTIONS, null);
        cursor.moveToFirst();
        int count = cursor.getInt(0);
        cursor.close();
        return count;
    }

    private int countQuestions(int topic) {
        Cursor questions = database.selectQuestions(topic);
        int count = questions.getCount();
        questions.close();
        return count;
    }

    private boolean hardestContains(String question) {
        Cursor hardest = database.selectHardestQuestions(10);
        boolean found = false;
        while (hardest.moveToNext()) {
            found |= question.equals(hardest.getString(0));
        }
        hardest.close();
        return found;
    }

    private boolean hardestOrAnyHistoryFor(int questionId) {
        Cursor history = database.getReadableDatabase().rawQuery(
                "SELECT 1 FROM " + Database.TABLE_HISTORY + " WHERE question_id = ?", new String[]{String.valueOf(questionId)});
        boolean found = history.moveToFirst();
        history.close();
        return found;
    }

    private void assertImportFails(String json) {
        try {
            database.importJson(json, true);
            fail("import should fail: " + json);
        } catch (JSONException expected) {
            // expected
        }
    }

    private static void assertArrayEquals(int[] expected, int[] actual) {
        org.junit.Assert.assertArrayEquals(expected, actual);
    }
}
