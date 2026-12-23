package dev.keisuzuki.taskreflow.event;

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
 * 固定イベント API の，期間での取得・単発の追加・1件の更新・1件の削除を確かめる．
 * 繰り返しイベントの定義から実体を生成する動きは，ここでは扱わない．
 */
@DisplayName("固定イベント API")
class FixedEventApiTest extends ApiTestBase {

    @Nested
    @DisplayName("GET /api/fixed-events")
    class ListFixedEvents {

        @Test
        @DisplayName("期間の両端の日を含み，その外の日は含まない")
        void includesBothEndsOfRange() throws Exception {
            insertFixedEvent(null, "前日", "2026-05-31", "10:00", "11:00");
            insertFixedEvent(null, "初日", "2026-06-01", "10:00", "11:00");
            insertFixedEvent(null, "最終日", "2026-06-07", "10:00", "11:00");
            insertFixedEvent(null, "翌日", "2026-06-08", "10:00", "11:00");

            mockMvc.perform(get("/api/fixed-events?from=2026-06-01&to=2026-06-07"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)))
                    .andExpect(jsonPath("$[0].title").value("初日"))
                    .andExpect(jsonPath("$[1].title").value("最終日"));
        }

        @Test
        @DisplayName("日付の順，同じ日なら開始時刻の順で返す")
        void ordersByDateThenStartTime() throws Exception {
            // 並び替えを確かめるため，返ってほしい順とは逆に入れる
            insertFixedEvent(null, "火曜の午後", "2026-06-02", "13:00", "14:00");
            insertFixedEvent(null, "火曜の朝", "2026-06-02", "09:00", "10:00");
            insertFixedEvent(null, "月曜の夜", "2026-06-01", "20:00", "21:00");

            mockMvc.perform(get("/api/fixed-events?from=2026-06-01&to=2026-06-07"))
                    .andExpect(jsonPath("$[0].title").value("月曜の夜"))
                    .andExpect(jsonPath("$[1].title").value("火曜の朝"))
                    .andExpect(jsonPath("$[2].title").value("火曜の午後"));
        }

        @Test
        @DisplayName("単発と繰り返し由来を区別なく返し，recurringEventId で見分けられる")
        void returnsSingleAndGeneratedEventsTogether() throws Exception {
            // 表を空にするとき採番も 1 に戻しているので，最初に入れた定義の id は 1 になる
            insertRecurringEvent();
            insertFixedEvent(1L, "毎週のゼミ", "2026-06-01", "13:00", "15:00");
            insertFixedEvent(null, "歯医者", "2026-06-02", "10:00", "11:00");

            mockMvc.perform(get("/api/fixed-events?from=2026-06-01&to=2026-06-07"))
                    .andExpect(jsonPath("$", hasSize(2)))
                    .andExpect(jsonPath("$[0].title").value("毎週のゼミ"))
                    .andExpect(jsonPath("$[0].recurringEventId").value(1))
                    .andExpect(jsonPath("$[1].title").value("歯医者"))
                    .andExpect(jsonPath("$[1].recurringEventId").value(nullValue()));
        }

        @Test
        @DisplayName("開始が終了より後の期間なら 400 を返す")
        void rejectsReversedRange() throws Exception {
            mockMvc.perform(get("/api/fixed-events?from=2026-06-07&to=2026-06-01"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").exists());
        }
    }

    @Nested
    @DisplayName("POST /api/fixed-events")
    class CreateFixedEvent {

        @Test
        @DisplayName("単発の予定を作り，採番された id を含めて返す")
        void createsSingleEvent() throws Exception {
            mockMvc.perform(post("/api/fixed-events")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": "歯医者", "description": "マイナンバーカードを持っていく",
                                     "date": "2026-06-02", "startTime": "10:00", "endTime": "11:00"}
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.id").value(1))
                    .andExpect(jsonPath("$.title").value("歯医者"))
                    .andExpect(jsonPath("$.description").value("マイナンバーカードを持っていく"))
                    .andExpect(jsonPath("$.recurringEventId").value(nullValue()))
                    .andExpect(jsonPath("$.date").value("2026-06-02"))
                    .andExpect(jsonPath("$.startTime").value("10:00"))
                    .andExpect(jsonPath("$.endTime").value("11:00"));

            mockMvc.perform(get("/api/fixed-events?from=2026-06-02&to=2026-06-02"))
                    .andExpect(jsonPath("$", hasSize(1)));
        }

        @Test
        @DisplayName("補足は省略できる")
        void acceptsMissingDescription() throws Exception {
            mockMvc.perform(post("/api/fixed-events")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": "歯医者",
                                     "date": "2026-06-02", "startTime": "10:00", "endTime": "11:00"}
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.description").value(nullValue()));
        }

        @Test
        @DisplayName("同じ日の他の予定と時間帯が重なっていても作れる")
        void acceptsOverlappingEvent() throws Exception {
            insertFixedEvent(null, "電車で移動", "2026-06-02", "10:00", "12:00");

            mockMvc.perform(post("/api/fixed-events")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": "授業の録画を見る",
                                     "date": "2026-06-02", "startTime": "11:00", "endTime": "13:00"}
                                    """))
                    .andExpect(status().isCreated());

            mockMvc.perform(get("/api/fixed-events?from=2026-06-02&to=2026-06-02"))
                    .andExpect(jsonPath("$", hasSize(2)));
        }

        @Test
        @DisplayName("終了が開始と同じ時刻なら 400 を返し，終了時刻の項目にメッセージを付ける")
        void rejectsEndTimeEqualToStartTime() throws Exception {
            mockMvc.perform(post("/api/fixed-events")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": "歯医者",
                                     "date": "2026-06-02", "startTime": "10:00", "endTime": "10:00"}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.endTime").value("終了は開始より後にしてください"));
        }

        @Test
        @DisplayName("名前が空白だけなら 400 を返し，名前の項目にメッセージを付けて，何も作らない")
        void rejectsBlankTitle() throws Exception {
            mockMvc.perform(post("/api/fixed-events")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": "  ",
                                     "date": "2026-06-02", "startTime": "10:00", "endTime": "11:00"}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.title").value("予定の名前を入力してください"));

            mockMvc.perform(get("/api/fixed-events?from=2026-06-02&to=2026-06-02"))
                    .andExpect(jsonPath("$", hasSize(0)));
        }
    }

    @Nested
    @DisplayName("PUT /api/fixed-events/{id}")
    class UpdateFixedEvent {

        @Test
        @DisplayName("指定した1件を送った内容に書き換え，他の予定は変えない")
        void updatesOnlyTheGivenEvent() throws Exception {
            insertFixedEvent(null, "歯医者", "2026-06-02", "10:00", "11:00");
            insertFixedEvent(null, "面接", "2026-06-03", "14:00", "15:00");

            mockMvc.perform(put("/api/fixed-events/1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": "歯医者（再診）", "description": "保険証を持っていく",
                                     "date": "2026-06-04", "startTime": "16:00", "endTime": "16:30"}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(1))
                    .andExpect(jsonPath("$.title").value("歯医者（再診）"))
                    .andExpect(jsonPath("$.description").value("保険証を持っていく"))
                    .andExpect(jsonPath("$.date").value("2026-06-04"))
                    .andExpect(jsonPath("$.startTime").value("16:00"))
                    .andExpect(jsonPath("$.endTime").value("16:30"));

            mockMvc.perform(get("/api/fixed-events?from=2026-06-01&to=2026-06-07"))
                    .andExpect(jsonPath("$", hasSize(2)))
                    .andExpect(jsonPath("$[0].title").value("面接"))
                    .andExpect(jsonPath("$[0].startTime").value("14:00"))
                    .andExpect(jsonPath("$[1].title").value("歯医者（再診）"));
        }

        @Test
        @DisplayName("繰り返し由来の予定を書き換えると，定義から切り離されて単発になり，他の週の予定は変わらない")
        void detachesGeneratedEventFromDefinition() throws Exception {
            insertRecurringEvent();
            insertFixedEvent(1L, "毎週のゼミ", "2026-06-01", "13:00", "15:00");
            insertFixedEvent(1L, "毎週のゼミ", "2026-06-08", "13:00", "15:00");

            mockMvc.perform(put("/api/fixed-events/1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": "毎週のゼミ", "date": "2026-06-01",
                                     "startTime": "15:00", "endTime": "17:00"}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.recurringEventId").value(nullValue()));

            mockMvc.perform(get("/api/fixed-events?from=2026-06-01&to=2026-06-14"))
                    .andExpect(jsonPath("$", hasSize(2)))
                    .andExpect(jsonPath("$[0].startTime").value("15:00"))
                    .andExpect(jsonPath("$[0].recurringEventId").value(nullValue()))
                    .andExpect(jsonPath("$[1].startTime").value("13:00"))
                    .andExpect(jsonPath("$[1].recurringEventId").value(1));
        }

        @Test
        @DisplayName("繰り返し由来の予定を別の日へ動かしても，元の日に予定は作り直されない")
        void doesNotRegenerateOnOriginalDate() throws Exception {
            insertRecurringEvent();
            insertFixedEvent(1L, "毎週のゼミ", "2026-06-01", "13:00", "15:00");

            mockMvc.perform(put("/api/fixed-events/1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": "毎週のゼミ", "date": "2026-06-02",
                                     "startTime": "13:00", "endTime": "15:00"}
                                    """))
                    .andExpect(status().isOk());

            // 元の日（6/1）は生成済みの期間の中．取得し直しても，そこに実体は増えない
            mockMvc.perform(get("/api/fixed-events?from=2026-06-01&to=2026-06-07"))
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].date").value("2026-06-02"));
        }

        @Test
        @DisplayName("存在しない id なら 404 を返す")
        void returnsNotFoundForUnknownId() throws Exception {
            mockMvc.perform(put("/api/fixed-events/999")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": "歯医者", "date": "2026-06-02",
                                     "startTime": "10:00", "endTime": "11:00"}
                                    """))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.message").exists());
        }

        @Test
        @DisplayName("終了が開始より前なら 400 を返し，終了時刻の項目にメッセージを付けて，何も変えない")
        void rejectsEndTimeBeforeStartTime() throws Exception {
            insertFixedEvent(null, "歯医者", "2026-06-02", "10:00", "11:00");

            mockMvc.perform(put("/api/fixed-events/1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": "歯医者", "date": "2026-06-02",
                                     "startTime": "12:00", "endTime": "11:00"}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.endTime").exists());

            mockMvc.perform(get("/api/fixed-events?from=2026-06-02&to=2026-06-02"))
                    .andExpect(jsonPath("$[0].startTime").value("10:00"));
        }

        @Test
        @DisplayName("名前が空白だけなら 400 を返し，名前の項目にメッセージを付けて，何も変えない")
        void rejectsBlankTitle() throws Exception {
            insertFixedEvent(null, "歯医者", "2026-06-02", "10:00", "11:00");

            mockMvc.perform(put("/api/fixed-events/1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": "  ", "date": "2026-06-02",
                                     "startTime": "10:00", "endTime": "11:00"}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.title").exists());

            mockMvc.perform(get("/api/fixed-events?from=2026-06-02&to=2026-06-02"))
                    .andExpect(jsonPath("$[0].title").value("歯医者"));
        }
    }

    @Nested
    @DisplayName("DELETE /api/fixed-events/{id}")
    class DeleteFixedEvent {

        @Test
        @DisplayName("単発の予定を，指定した1件だけ消す")
        void deletesOnlyTheGivenSingleEvent() throws Exception {
            insertFixedEvent(null, "歯医者", "2026-06-02", "10:00", "11:00");
            insertFixedEvent(null, "面接", "2026-06-03", "14:00", "15:00");

            mockMvc.perform(delete("/api/fixed-events/1"))
                    .andExpect(status().isNoContent());

            mockMvc.perform(get("/api/fixed-events?from=2026-06-01&to=2026-06-07"))
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].title").value("面接"));
        }

        @Test
        @DisplayName("繰り返し由来の予定を消すと，その日の1件だけが消え，定義と他の週の予定は残る")
        void deletesOnlyOneOccurrenceOfRecurringEvent() throws Exception {
            insertRecurringEvent();
            insertFixedEvent(1L, "毎週のゼミ", "2026-06-01", "13:00", "15:00");
            insertFixedEvent(1L, "毎週のゼミ", "2026-06-08", "13:00", "15:00");

            mockMvc.perform(delete("/api/fixed-events/1"))
                    .andExpect(status().isNoContent());

            mockMvc.perform(get("/api/fixed-events?from=2026-06-01&to=2026-06-14"))
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].date").value("2026-06-08"));
            mockMvc.perform(get("/api/recurring-events"))
                    .andExpect(jsonPath("$", hasSize(1)));
        }

        @Test
        @DisplayName("存在しない id なら 404 を返す")
        void returnsNotFoundForUnknownId() throws Exception {
            mockMvc.perform(delete("/api/fixed-events/999"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.message").exists());
        }
    }

    /**
     * 開発用ユーザーの固定イベントを，API を通さずに1行入れる．
     *
     * @param recurringEventId 生成元の定義の ID．単発の予定なら null
     */
    private void insertFixedEvent(
            Long recurringEventId, String title, String date, String startTime, String endTime) {
        jdbcClient.sql("""
                INSERT INTO fixed_events (user_id, title, recurring_event_id, date, start_time, end_time)
                VALUES (1, :title, CAST(:recurringEventId AS BIGINT),
                        CAST(:date AS DATE), CAST(:startTime AS TIME), CAST(:endTime AS TIME))
                """)
                .param("title", title)
                .param("recurringEventId", recurringEventId)
                .param("date", date)
                .param("startTime", startTime)
                .param("endTime", endTime)
                .update();
    }

    /**
     * 繰り返しイベントの定義を1行入れる．繰り返し由来の実体は定義を参照するので，先にこれが要る．
     * 遠い先まで生成済みにしておく．そうしないと，取得のときに定義から実体が生成され，
     * テストが用意した行に混ざる．
     */
    private void insertRecurringEvent() {
        jdbcClient.sql("""
                INSERT INTO recurring_events (user_id, title, day_of_week, start_time, end_time,
                                              generated_until)
                VALUES (1, '毎週のゼミ', 1, '13:00', '15:00', '2099-12-31')
                """)
                .update();
    }
}
