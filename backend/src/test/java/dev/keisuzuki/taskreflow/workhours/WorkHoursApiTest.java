package dev.keisuzuki.taskreflow.workhours;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.keisuzuki.taskreflow.ApiTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/**
 * 稼働時間 API の取得・登録・解除と，入力の検査を確かめる．
 */
@DisplayName("稼働時間 API")
class WorkHoursApiTest extends ApiTestBase {

    @Nested
    @DisplayName("GET /api/work-hours")
    class ListWorkHours {

        @Test
        @DisplayName("どの曜日も未設定なら，空の配列を返す")
        void returnsEmptyArrayWhenNothingIsSet() throws Exception {
            mockMvc.perform(get("/api/work-hours"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(0)));
        }

        @Test
        @DisplayName("設定済みの曜日だけを，曜日の順で返す")
        void returnsOnlySetDaysInDayOrder() throws Exception {
            // 並び替えを確かめるため，曜日の逆順で入れる
            insertWorkHours(3, "10:00", "19:00");
            insertWorkHours(1, "09:00", "18:00");

            mockMvc.perform(get("/api/work-hours"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)))
                    .andExpect(jsonPath("$[0].dayOfWeek").value(1))
                    .andExpect(jsonPath("$[1].dayOfWeek").value(3));
        }

        @Test
        @DisplayName("時刻を秒なしの HH:mm で返す")
        void returnsTimesAsHourAndMinute() throws Exception {
            insertWorkHours(1, "09:00", "18:30");

            mockMvc.perform(get("/api/work-hours"))
                    .andExpect(jsonPath("$[0].startTime").value("09:00"))
                    .andExpect(jsonPath("$[0].endTime").value("18:30"));
        }
    }

    @Nested
    @DisplayName("PUT /api/work-hours/{dayOfWeek}")
    class UpsertWorkHours {

        @Test
        @DisplayName("未設定の曜日に送ると，その曜日の稼働時間を作る")
        void createsWhenDayIsNotSet() throws Exception {
            mockMvc.perform(put("/api/work-hours/1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"startTime": "09:00", "endTime": "18:00"}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.dayOfWeek").value(1))
                    .andExpect(jsonPath("$.startTime").value("09:00"))
                    .andExpect(jsonPath("$.endTime").value("18:00"));

            mockMvc.perform(get("/api/work-hours"))
                    .andExpect(jsonPath("$", hasSize(1)));
        }

        @Test
        @DisplayName("設定済みの曜日に送ると，行を増やさずに置き換える")
        void replacesWhenDayIsAlreadySet() throws Exception {
            insertWorkHours(1, "09:00", "18:00");

            mockMvc.perform(put("/api/work-hours/1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"startTime": "13:00", "endTime": "22:00"}
                                    """))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/work-hours"))
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].startTime").value("13:00"))
                    .andExpect(jsonPath("$[0].endTime").value("22:00"));
        }

        @Test
        @DisplayName("曜日が 0〜6 の外なら 400 を返し，何も作らない")
        void rejectsDayOfWeekOutOfRange() throws Exception {
            mockMvc.perform(put("/api/work-hours/7")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"startTime": "09:00", "endTime": "18:00"}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").exists());

            mockMvc.perform(get("/api/work-hours"))
                    .andExpect(jsonPath("$", hasSize(0)));
        }

        @Test
        @DisplayName("終了が開始より前なら 400 を返し，終了時刻の項目にメッセージを付ける")
        void rejectsEndTimeBeforeStartTime() throws Exception {
            mockMvc.perform(put("/api/work-hours/1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"startTime": "18:00", "endTime": "09:00"}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.endTime").value("終了は開始より後にしてください"));
        }

        @Test
        @DisplayName("終了が開始と同じ時刻でも 400 を返す")
        void rejectsEndTimeEqualToStartTime() throws Exception {
            mockMvc.perform(put("/api/work-hours/1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"startTime": "09:00", "endTime": "09:00"}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.endTime").exists());
        }

        @Test
        @DisplayName("開始時刻が無ければ 400 を返し，開始時刻の項目にメッセージを付ける")
        void rejectsMissingStartTime() throws Exception {
            mockMvc.perform(put("/api/work-hours/1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"endTime": "18:00"}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.startTime").value("開始時刻を入力してください"));
        }
    }

    @Nested
    @DisplayName("DELETE /api/work-hours/{dayOfWeek}")
    class DeleteWorkHours {

        @Test
        @DisplayName("設定済みの曜日を解除すると，その曜日だけが未設定に戻る")
        void removesOnlyTheGivenDay() throws Exception {
            insertWorkHours(1, "09:00", "18:00");
            insertWorkHours(3, "10:00", "19:00");

            mockMvc.perform(delete("/api/work-hours/1"))
                    .andExpect(status().isNoContent());

            mockMvc.perform(get("/api/work-hours"))
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].dayOfWeek").value(3));
        }

        @Test
        @DisplayName("もともと未設定の曜日を解除しても，成功として扱う")
        void succeedsWhenDayIsNotSet() throws Exception {
            mockMvc.perform(delete("/api/work-hours/1"))
                    .andExpect(status().isNoContent());
        }

        @Test
        @DisplayName("曜日が 0〜6 の外なら 400 を返す")
        void rejectsDayOfWeekOutOfRange() throws Exception {
            mockMvc.perform(delete("/api/work-hours/7"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").exists());
        }
    }

    /**
     * 開発用ユーザーの稼働時間を，API を通さずに1行入れる．
     * 取得のテストの準備に登録の API を使うと，登録が壊れたときに取得のテストまで落ち，原因の場所が分からなくなる．
     */
    private void insertWorkHours(int dayOfWeek, String startTime, String endTime) {
        jdbcClient.sql("""
                INSERT INTO user_work_hours (user_id, day_of_week, start_time, end_time)
                VALUES (1, :dayOfWeek, CAST(:startTime AS TIME), CAST(:endTime AS TIME))
                """)
                .param("dayOfWeek", dayOfWeek)
                .param("startTime", startTime)
                .param("endTime", endTime)
                .update();
    }
}
