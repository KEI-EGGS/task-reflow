package dev.keisuzuki.taskreflow.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.keisuzuki.taskreflow.ApiTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/**
 * 繰り返しイベント API の一覧・作成・更新・削除と，定義から予定の実体を生成する動きを確かめる．
 */
@DisplayName("繰り返しイベント API")
class RecurringEventApiTest extends ApiTestBase {

    /** 更新で送る本文．名前と時刻を変え，曜日は水曜（3）にする． */
    private static final String WEDNESDAY_AFTERNOON = """
            {"title": "研究会", "dayOfWeek": 3, "startTime": "14:00", "endTime": "16:00"}
            """;

    /** 更新で送る本文．名前と時刻を変え，曜日は金曜（5）にする． */
    private static final String FRIDAY_AFTERNOON = """
            {"title": "研究会", "dayOfWeek": 5, "startTime": "14:00", "endTime": "16:00"}
            """;

    @Nested
    @DisplayName("GET /api/recurring-events")
    class ListRecurringEvents {

        @Test
        @DisplayName("曜日の順，同じ曜日なら開始時刻の順で返す")
        void ordersByDayOfWeekThenStartTime() throws Exception {
            // 並び替えを確かめるため，返ってほしい順とは逆に入れる
            insertRecurringEvent("水曜の午後", 3, "13:00", "15:00");
            insertRecurringEvent("水曜の朝", 3, "09:00", "10:30");
            insertRecurringEvent("月曜の夜", 1, "18:00", "22:00");

            mockMvc.perform(get("/api/recurring-events"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(3)))
                    .andExpect(jsonPath("$[0].title").value("月曜の夜"))
                    .andExpect(jsonPath("$[1].title").value("水曜の朝"))
                    .andExpect(jsonPath("$[2].title").value("水曜の午後"));
        }
    }

    @Nested
    @DisplayName("POST /api/recurring-events")
    class CreateRecurringEvent {

        @Test
        @DisplayName("定義を作り，採番された id を含めて返す")
        void createsDefinition() throws Exception {
            mockMvc.perform(post("/api/recurring-events")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": "ゼミ", "dayOfWeek": 3,
                                     "startTime": "13:00", "endTime": "15:00"}
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.id").value(1))
                    .andExpect(jsonPath("$.title").value("ゼミ"))
                    .andExpect(jsonPath("$.dayOfWeek").value(3))
                    .andExpect(jsonPath("$.startTime").value("13:00"))
                    .andExpect(jsonPath("$.endTime").value("15:00"))
                    .andExpect(jsonPath("$.generatedUntil").value(nullValue()));
        }

        @Test
        @DisplayName("定義を作っただけでは，予定の実体を作らない")
        void doesNotGenerateEventsOnCreate() throws Exception {
            mockMvc.perform(post("/api/recurring-events")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": "ゼミ", "dayOfWeek": 3,
                                     "startTime": "13:00", "endTime": "15:00"}
                                    """))
                    .andExpect(status().isCreated());

            // 取得の API は返す前に実体を生成するので，ここでは使わず，表を直接数える
            long count = jdbcClient.sql("SELECT count(*) FROM fixed_events")
                    .query(Long.class)
                    .single();
            assertThat(count).isZero();
        }

        @Test
        @DisplayName("終了が開始と同じ時刻なら 400 を返し，終了時刻の項目にメッセージを付ける")
        void rejectsEndTimeEqualToStartTime() throws Exception {
            mockMvc.perform(post("/api/recurring-events")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": "ゼミ", "dayOfWeek": 3,
                                     "startTime": "13:00", "endTime": "13:00"}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.endTime").value("終了は開始より後にしてください"));
        }

        @Test
        @DisplayName("曜日が 0〜6 の外なら 400 を返し，曜日の項目にメッセージを付ける")
        void rejectsDayOfWeekOutOfRange() throws Exception {
            mockMvc.perform(post("/api/recurring-events")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": "ゼミ", "dayOfWeek": 7,
                                     "startTime": "13:00", "endTime": "15:00"}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.dayOfWeek").value("曜日は 0〜6 で指定してください"));
        }

        @Test
        @DisplayName("曜日が無ければ 400 を返す．日曜として受け付けない")
        void rejectsMissingDayOfWeek() throws Exception {
            mockMvc.perform(post("/api/recurring-events")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": "ゼミ",
                                     "startTime": "13:00", "endTime": "15:00"}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.dayOfWeek").value("曜日を選んでください"));
        }
    }

    @Nested
    @DisplayName("定義からの予定の生成（GET /api/fixed-events）")
    class GenerateFixedEvents {

        @Test
        @DisplayName("今日の曜日の定義は，今日の予定を生成する．名前と時刻は定義から引き継ぐ")
        void generatesTodaysEvent() throws Exception {
            insertRecurringEvent("ゼミ", 3, "13:00", "15:00");

            mockMvc.perform(get("/api/fixed-events?from=2026-06-01&to=2026-06-07"))
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].date").value("2026-06-03"))
                    .andExpect(jsonPath("$[0].title").value("ゼミ"))
                    .andExpect(jsonPath("$[0].startTime").value("13:00"))
                    .andExpect(jsonPath("$[0].endTime").value("15:00"))
                    .andExpect(jsonPath("$[0].recurringEventId").value(1));
        }

        @Test
        @DisplayName("同じ週でも，今日より前の曜日の予定は生成しない")
        void doesNotGenerateBeforeToday() throws Exception {
            insertRecurringEvent("月曜のバイト", 1, "18:00", "22:00");
            insertRecurringEvent("金曜のバイト", 5, "18:00", "22:00");

            mockMvc.perform(get("/api/fixed-events?from=2026-06-01&to=2026-06-07"))
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].title").value("金曜のバイト"))
                    .andExpect(jsonPath("$[0].date").value("2026-06-05"));
        }

        @Test
        @DisplayName("取得した期間の終わりまで，生成済みの印を進める")
        void advancesGeneratedUntil() throws Exception {
            insertRecurringEvent("ゼミ", 3, "13:00", "15:00");

            mockMvc.perform(get("/api/fixed-events?from=2026-06-01&to=2026-06-07"));

            mockMvc.perform(get("/api/recurring-events"))
                    .andExpect(jsonPath("$[0].generatedUntil").value("2026-06-07"));
        }

        @Test
        @DisplayName("同じ期間をもう一度取得しても，予定は増えない")
        void doesNotDuplicateOnSecondFetch() throws Exception {
            insertRecurringEvent("ゼミ", 3, "13:00", "15:00");

            mockMvc.perform(get("/api/fixed-events?from=2026-06-01&to=2026-06-07"));

            mockMvc.perform(get("/api/fixed-events?from=2026-06-01&to=2026-06-07"))
                    .andExpect(jsonPath("$", hasSize(1)));
        }

        @Test
        @DisplayName("先の週を先に取得しても，手前の週の予定が抜けない")
        void fillsWeeksBeforeTheFetchedRange() throws Exception {
            insertRecurringEvent("金曜のバイト", 5, "18:00", "22:00");

            mockMvc.perform(get("/api/fixed-events?from=2026-06-15&to=2026-06-21"));

            mockMvc.perform(get("/api/fixed-events?from=2026-06-01&to=2026-06-21"))
                    .andExpect(jsonPath("$", hasSize(3)))
                    .andExpect(jsonPath("$[0].date").value("2026-06-05"))
                    .andExpect(jsonPath("$[1].date").value("2026-06-12"))
                    .andExpect(jsonPath("$[2].date").value("2026-06-19"));
        }

        @Test
        @DisplayName("今日より前の期間を取得しても，予定を生成せず，生成済みの印も進めない")
        void doesNothingForPastRange() throws Exception {
            insertRecurringEvent("金曜のバイト", 5, "18:00", "22:00");

            mockMvc.perform(get("/api/fixed-events?from=2026-05-25&to=2026-05-31"))
                    .andExpect(jsonPath("$", hasSize(0)));

            mockMvc.perform(get("/api/recurring-events"))
                    .andExpect(jsonPath("$[0].generatedUntil").value(nullValue()));
        }

        @Test
        @DisplayName("1件だけ消した予定は，もう一度取得しても，先の週を取得しても復活しない")
        void doesNotRegenerateDeletedOccurrence() throws Exception {
            insertRecurringEvent("ゼミ", 3, "13:00", "15:00");
            mockMvc.perform(get("/api/fixed-events?from=2026-06-01&to=2026-06-07"));

            // 最初に生成された予定（06-03）の id は 1
            mockMvc.perform(delete("/api/fixed-events/1"))
                    .andExpect(status().isNoContent());

            mockMvc.perform(get("/api/fixed-events?from=2026-06-01&to=2026-06-14"))
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].date").value("2026-06-10"));
        }
    }

    @Nested
    @DisplayName("PUT /api/recurring-events/{id}")
    class UpdateRecurringEvent {

        @Test
        @DisplayName("定義を送った内容に書き換えて返す")
        void updatesDefinition() throws Exception {
            insertRecurringEvent("ゼミ", 3, "13:00", "15:00");

            mockMvc.perform(put("/api/recurring-events/1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": "研究会", "description": "3階の会議室",
                                     "dayOfWeek": 3, "startTime": "14:00", "endTime": "16:00"}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(1))
                    .andExpect(jsonPath("$.title").value("研究会"))
                    .andExpect(jsonPath("$.description").value("3階の会議室"))
                    .andExpect(jsonPath("$.dayOfWeek").value(3))
                    .andExpect(jsonPath("$.startTime").value("14:00"))
                    .andExpect(jsonPath("$.endTime").value("16:00"));

            mockMvc.perform(get("/api/recurring-events"))
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].title").value("研究会"));
        }

        @Test
        @DisplayName("曜日を変えなければ，今日の予定と先の予定を，繋がりを保ったまま新しい名前と時刻にする")
        void rewritesEventsFromToday() throws Exception {
            insertRecurringEvent("ゼミ", 3, "13:00", "15:00");
            mockMvc.perform(get("/api/fixed-events?from=2026-06-01&to=2026-06-14"));

            mockMvc.perform(put("/api/recurring-events/1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(WEDNESDAY_AFTERNOON))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/fixed-events?from=2026-06-01&to=2026-06-14"))
                    .andExpect(jsonPath("$", hasSize(2)))
                    .andExpect(jsonPath("$[0].date").value("2026-06-03"))
                    .andExpect(jsonPath("$[0].title").value("研究会"))
                    .andExpect(jsonPath("$[0].startTime").value("14:00"))
                    .andExpect(jsonPath("$[0].endTime").value("16:00"))
                    .andExpect(jsonPath("$[0].recurringEventId").value(1))
                    .andExpect(jsonPath("$[1].date").value("2026-06-10"))
                    .andExpect(jsonPath("$[1].startTime").value("14:00"));
        }

        @Test
        @DisplayName("曜日を変えなければ，今日より前の予定は変えない")
        void keepsPastEventsWhenDayIsSame() throws Exception {
            insertRecurringEvent("ゼミ", 3, "13:00", "15:00");
            insertFixedEvent(1L, "ゼミ", "2026-05-27");

            mockMvc.perform(put("/api/recurring-events/1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(WEDNESDAY_AFTERNOON))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/fixed-events?from=2026-05-25&to=2026-05-31"))
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].title").value("ゼミ"))
                    .andExpect(jsonPath("$[0].startTime").value("13:00"))
                    .andExpect(jsonPath("$[0].recurringEventId").value(1));
        }

        @Test
        @DisplayName("曜日を変えなければ，1件だけ消した予定は復活しない")
        void keepsDeletedOccurrenceDeletedWhenDayIsSame() throws Exception {
            insertRecurringEvent("ゼミ", 3, "13:00", "15:00");
            mockMvc.perform(get("/api/fixed-events?from=2026-06-01&to=2026-06-14"));
            // 最初に生成された予定（06-03）の id は 1
            mockMvc.perform(delete("/api/fixed-events/1"));

            mockMvc.perform(put("/api/recurring-events/1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(WEDNESDAY_AFTERNOON))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/fixed-events?from=2026-06-01&to=2026-06-14"))
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].date").value("2026-06-10"))
                    .andExpect(jsonPath("$[0].startTime").value("14:00"));
        }

        @Test
        @DisplayName("繰り返しから切り離した予定と，単発の予定には触らない")
        void leavesDetachedAndSingleEventsUntouched() throws Exception {
            insertRecurringEvent("ゼミ", 3, "13:00", "15:00");
            mockMvc.perform(get("/api/fixed-events?from=2026-06-01&to=2026-06-07"));
            // 生成された予定（06-03，id は 1）を1件だけ書き換え，定義から切り離す
            mockMvc.perform(put("/api/fixed-events/1")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                            {"title": "ゼミ（教室変更）", "date": "2026-06-03",
                             "startTime": "10:00", "endTime": "12:00"}
                            """));
            insertFixedEvent(null, "歯医者", "2026-06-04");

            mockMvc.perform(put("/api/recurring-events/1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(WEDNESDAY_AFTERNOON))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/fixed-events?from=2026-06-01&to=2026-06-07"))
                    .andExpect(jsonPath("$", hasSize(2)))
                    .andExpect(jsonPath("$[0].title").value("ゼミ（教室変更）"))
                    .andExpect(jsonPath("$[0].startTime").value("10:00"))
                    .andExpect(jsonPath("$[1].title").value("歯医者"))
                    .andExpect(jsonPath("$[1].startTime").value("13:00"));
        }

        @Test
        @DisplayName("曜日を変えると，今日以降の元の曜日の予定を消し，次の取得で新しい曜日に生成する")
        void movesEventsFromTodayToNewDay() throws Exception {
            insertRecurringEvent("ゼミ", 3, "13:00", "15:00");
            mockMvc.perform(get("/api/fixed-events?from=2026-06-01&to=2026-06-14"));

            // 生成済みの印は，昨日（今日 06-03 の前の日）に戻る
            mockMvc.perform(put("/api/recurring-events/1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(FRIDAY_AFTERNOON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.dayOfWeek").value(5))
                    .andExpect(jsonPath("$.generatedUntil").value("2026-06-02"));

            mockMvc.perform(get("/api/fixed-events?from=2026-06-01&to=2026-06-14"))
                    .andExpect(jsonPath("$", hasSize(2)))
                    .andExpect(jsonPath("$[0].date").value("2026-06-05"))
                    .andExpect(jsonPath("$[0].title").value("研究会"))
                    .andExpect(jsonPath("$[0].startTime").value("14:00"))
                    .andExpect(jsonPath("$[0].recurringEventId").value(1))
                    .andExpect(jsonPath("$[1].date").value("2026-06-12"));
        }

        @Test
        @DisplayName("新しい曜日が今日なら，今日の予定を生成する")
        void generatesTodaysEventWhenNewDayIsToday() throws Exception {
            insertRecurringEvent("バイト", 5, "18:00", "22:00");
            mockMvc.perform(get("/api/fixed-events?from=2026-06-01&to=2026-06-07"));

            mockMvc.perform(put("/api/recurring-events/1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(WEDNESDAY_AFTERNOON))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/fixed-events?from=2026-06-01&to=2026-06-07"))
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].date").value("2026-06-03"));
        }

        @Test
        @DisplayName("曜日を変えても，今日より前の予定は元の曜日のまま残す")
        void keepsPastEventsOnOldDay() throws Exception {
            insertRecurringEvent("ゼミ", 3, "13:00", "15:00");
            insertFixedEvent(1L, "ゼミ", "2026-05-27");
            mockMvc.perform(get("/api/fixed-events?from=2026-06-01&to=2026-06-07"));

            mockMvc.perform(put("/api/recurring-events/1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(FRIDAY_AFTERNOON))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/fixed-events?from=2026-05-25&to=2026-06-07"))
                    .andExpect(jsonPath("$", hasSize(2)))
                    .andExpect(jsonPath("$[0].date").value("2026-05-27"))
                    .andExpect(jsonPath("$[0].title").value("ゼミ"))
                    .andExpect(jsonPath("$[0].startTime").value("13:00"))
                    .andExpect(jsonPath("$[1].date").value("2026-06-05"));
        }

        @Test
        @DisplayName("生成済みの印が昨日より前でも，今日より前の日に新しい曜日の予定を生成しない")
        void doesNotGenerateNewDayBeforeToday() throws Exception {
            insertRecurringEvent("ゼミ", 3, "13:00", "15:00");
            // しばらく取得していなかった定義．印は 2 週間前で止まっている
            jdbcClient.sql("UPDATE recurring_events SET generated_until = '2026-05-20' WHERE id = 1")
                    .update();

            mockMvc.perform(put("/api/recurring-events/1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(FRIDAY_AFTERNOON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.generatedUntil").value("2026-06-02"));

            // 印と今日の間にある金曜（05-22，05-29）には生成しない
            mockMvc.perform(get("/api/fixed-events?from=2026-05-18&to=2026-06-07"))
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].date").value("2026-06-05"));
        }

        @Test
        @DisplayName("まだ予定を生成していない定義は，曜日を変えても，生成済みの印を付けない")
        void keepsGeneratedUntilNullForUnexpandedDefinition() throws Exception {
            insertRecurringEvent("ゼミ", 3, "13:00", "15:00");

            mockMvc.perform(put("/api/recurring-events/1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(FRIDAY_AFTERNOON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.generatedUntil").value(nullValue()));
        }

        @Test
        @DisplayName("存在しない id なら 404 を返し，何も変えない")
        void returnsNotFoundAndChangesNothing() throws Exception {
            insertRecurringEvent("ゼミ", 3, "13:00", "15:00");
            insertFixedEvent(1L, "ゼミ", "2026-06-03");

            mockMvc.perform(put("/api/recurring-events/999")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(FRIDAY_AFTERNOON))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.message").exists());

            assertUnchanged();
        }

        @Test
        @DisplayName("終了が開始より前，または曜日が 0〜6 の外なら 400 を返し，何も変えない")
        void rejectsInvalidBodyAndChangesNothing() throws Exception {
            insertRecurringEvent("ゼミ", 3, "13:00", "15:00");
            insertFixedEvent(1L, "ゼミ", "2026-06-03");

            mockMvc.perform(put("/api/recurring-events/1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": "研究会", "dayOfWeek": 5,
                                     "startTime": "16:00", "endTime": "14:00"}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.endTime").exists());
            mockMvc.perform(put("/api/recurring-events/1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": "研究会", "dayOfWeek": 7,
                                     "startTime": "14:00", "endTime": "16:00"}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.dayOfWeek").exists());

            assertUnchanged();
        }

        /** 水曜のゼミの定義と，06-03 の予定が，用意したときのまま残っていることを確かめる． */
        private void assertUnchanged() throws Exception {
            mockMvc.perform(get("/api/recurring-events"))
                    .andExpect(jsonPath("$[0].title").value("ゼミ"))
                    .andExpect(jsonPath("$[0].dayOfWeek").value(3));
            mockMvc.perform(get("/api/fixed-events?from=2026-06-01&to=2026-06-07"))
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].date").value("2026-06-03"))
                    .andExpect(jsonPath("$[0].title").value("ゼミ"));
        }
    }

    @Nested
    @DisplayName("DELETE /api/recurring-events/{id}")
    class DeleteRecurringEvent {

        @Test
        @DisplayName("今日より前の予定は，繰り返しとの繋がりを外して単発の予定として残す")
        void keepsPastEventsAsSingleEvents() throws Exception {
            insertRecurringEvent("ゼミ", 3, "13:00", "15:00");
            insertFixedEvent(1L, "ゼミ", "2026-05-27");

            mockMvc.perform(delete("/api/recurring-events/1"))
                    .andExpect(status().isNoContent());

            mockMvc.perform(get("/api/fixed-events?from=2026-05-25&to=2026-05-31"))
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].date").value("2026-05-27"))
                    .andExpect(jsonPath("$[0].recurringEventId").value(nullValue()));
        }

        @Test
        @DisplayName("今日の予定と先の予定は，定義と一緒に消す")
        void deletesEventsFromTodayWithDefinition() throws Exception {
            insertRecurringEvent("ゼミ", 3, "13:00", "15:00");
            insertFixedEvent(1L, "ゼミ", "2026-06-03");
            insertFixedEvent(1L, "ゼミ", "2026-06-10");

            mockMvc.perform(delete("/api/recurring-events/1"))
                    .andExpect(status().isNoContent());

            mockMvc.perform(get("/api/fixed-events?from=2026-06-01&to=2026-06-14"))
                    .andExpect(jsonPath("$", hasSize(0)));
            mockMvc.perform(get("/api/recurring-events"))
                    .andExpect(jsonPath("$", hasSize(0)));
        }

        @Test
        @DisplayName("他の定義とその予定，単発の予定には触らない")
        void leavesOtherEventsUntouched() throws Exception {
            insertRecurringEvent("ゼミ", 3, "13:00", "15:00");
            insertRecurringEvent("金曜のバイト", 5, "18:00", "22:00");
            insertFixedEvent(1L, "ゼミ", "2026-06-03");
            insertFixedEvent(null, "歯医者", "2026-06-04");
            insertFixedEvent(2L, "金曜のバイト", "2026-06-05");

            mockMvc.perform(delete("/api/recurring-events/1"))
                    .andExpect(status().isNoContent());

            mockMvc.perform(get("/api/fixed-events?from=2026-06-01&to=2026-06-07"))
                    .andExpect(jsonPath("$", hasSize(2)))
                    .andExpect(jsonPath("$[0].title").value("歯医者"))
                    .andExpect(jsonPath("$[1].title").value("金曜のバイト"));
            mockMvc.perform(get("/api/recurring-events"))
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].title").value("金曜のバイト"));
        }

        @Test
        @DisplayName("単発として残った過去の予定は，固定イベントの削除で消せる")
        void detachedEventCanBeDeletedAsSingleEvent() throws Exception {
            insertRecurringEvent("ゼミ", 3, "13:00", "15:00");
            insertFixedEvent(1L, "ゼミ", "2026-05-27");
            mockMvc.perform(delete("/api/recurring-events/1"));

            mockMvc.perform(delete("/api/fixed-events/1"))
                    .andExpect(status().isNoContent());

            mockMvc.perform(get("/api/fixed-events?from=2026-05-25&to=2026-05-31"))
                    .andExpect(jsonPath("$", hasSize(0)));
        }

        @Test
        @DisplayName("存在しない id なら 404 を返し，何も消さない")
        void returnsNotFoundAndChangesNothing() throws Exception {
            insertRecurringEvent("ゼミ", 3, "13:00", "15:00");
            insertFixedEvent(1L, "ゼミ", "2026-06-03");

            mockMvc.perform(delete("/api/recurring-events/999"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.message").exists());

            mockMvc.perform(get("/api/fixed-events?from=2026-06-01&to=2026-06-07"))
                    .andExpect(jsonPath("$", hasSize(1)));
            mockMvc.perform(get("/api/recurring-events"))
                    .andExpect(jsonPath("$", hasSize(1)));
        }
    }

    /**
     * 開発用ユーザーの繰り返しイベントの定義を，API を通さずに1行入れる．
     * 生成済みの印は付けない（まだ一度も実体を生成していない定義になる）．
     *
     * @param dayOfWeek 0:日曜 〜 6:土曜
     */
    private void insertRecurringEvent(String title, int dayOfWeek, String startTime, String endTime) {
        jdbcClient.sql("""
                INSERT INTO recurring_events (user_id, title, day_of_week, start_time, end_time)
                VALUES (1, :title, :dayOfWeek, CAST(:startTime AS TIME), CAST(:endTime AS TIME))
                """)
                .param("title", title)
                .param("dayOfWeek", dayOfWeek)
                .param("startTime", startTime)
                .param("endTime", endTime)
                .update();
    }

    /**
     * 開発用ユーザーの固定イベントを，API を通さずに1行入れる．時刻は 13:00〜15:00 で固定．
     * 今日より前の日付の，繰り返し由来の予定を用意するのに使う．
     * 定義からの生成は今日以降しか作らないので，API を通すだけでは用意できない．
     *
     * @param recurringEventId 生成元の定義の ID．単発の予定なら null
     */
    private void insertFixedEvent(Long recurringEventId, String title, String date) {
        jdbcClient.sql("""
                INSERT INTO fixed_events (user_id, title, recurring_event_id, date, start_time, end_time)
                VALUES (1, :title, CAST(:recurringEventId AS BIGINT), CAST(:date AS DATE), '13:00', '15:00')
                """)
                .param("title", title)
                .param("recurringEventId", recurringEventId)
                .param("date", date)
                .update();
    }
}
