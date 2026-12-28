package dev.keisuzuki.taskreflow.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import dev.keisuzuki.taskreflow.ApiTestBase;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

/**
 * タスク API の，未完了と完了済みの取得・作成・内容の更新・完了の切り替え・削除を確かめる．
 */
@DisplayName("タスク API")
class TaskApiTest extends ApiTestBase {

    /** 完了済みのタスクを用意するときに入れる，完了にした日時． */
    private static final String COMPLETED_AT = "2026-06-01T10:00:00+09:00";

    @Nested
    @DisplayName("GET /api/tasks")
    class ListIncompleteTasks {

        @Test
        @DisplayName("未完了のタスクだけを返し，完了済みは含めない")
        void returnsOnlyIncompleteTasks() throws Exception {
            insertTask("未完了", "2026-06-10", null);
            insertTask("完了済み", "2026-06-10", COMPLETED_AT);

            mockMvc.perform(get("/api/tasks"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].title").value("未完了"))
                    .andExpect(jsonPath("$[0].completedAt").value(nullValue()));
        }

        @Test
        @DisplayName("締め切りの順ではなく，登録した順で返す")
        void ordersByRegistration() throws Exception {
            // 並べ方は画面が決める．締め切りの順に並べ替えていないことを確かめるため，
            // 締め切りの遅いものを先に入れる
            insertTask("先に登録・締め切りは後", "2026-06-20", null);
            insertTask("後に登録・締め切りは先", "2026-06-05", null);
            insertTask("締め切りなし", null, null);

            mockMvc.perform(get("/api/tasks"))
                    .andExpect(jsonPath("$[0].title").value("先に登録・締め切りは後"))
                    .andExpect(jsonPath("$[1].title").value("後に登録・締め切りは先"))
                    .andExpect(jsonPath("$[2].title").value("締め切りなし"));
        }

        @Test
        @DisplayName("1件も無ければ空の配列を返す")
        void returnsEmptyArrayWhenNoTasks() throws Exception {
            mockMvc.perform(get("/api/tasks"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(0)));
        }
    }

    @Nested
    @DisplayName("GET /api/tasks/completed")
    class ListCompletedTasks {

        @Test
        @DisplayName("完了済みだけを，完了にした日時の新しい順で返す")
        void returnsCompletedTasksNewestFirst() throws Exception {
            // 並び替えを確かめるため，返ってほしい順とは違う順に入れる
            insertTask("2 番めに新しい", null, "2026-06-02T10:00:00+09:00");
            insertTask("未完了", null, null);
            insertTask("いちばん古い", null, "2026-06-01T10:00:00+09:00");
            insertTask("いちばん新しい", null, "2026-06-03T10:00:00+09:00");

            mockMvc.perform(get("/api/tasks/completed"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.tasks", hasSize(3)))
                    .andExpect(jsonPath("$.tasks[0].title").value("いちばん新しい"))
                    .andExpect(jsonPath("$.tasks[1].title").value("2 番めに新しい"))
                    .andExpect(jsonPath("$.tasks[2].title").value("いちばん古い"))
                    .andExpect(jsonPath("$.hasMore").value(false));
        }

        @Test
        @DisplayName("完了済みが 1 件も無ければ，空の並びと「続きなし」を返す")
        void returnsEmptyPageWhenNoCompletedTasks() throws Exception {
            insertTask("未完了", null, null);

            mockMvc.perform(get("/api/tasks/completed"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.tasks", hasSize(0)))
                    .andExpect(jsonPath("$.hasMore").value(false));
        }

        @Test
        @DisplayName("limit より多くあるときは，limit 件と「続きあり」を返す")
        void cutsAtLimitAndReportsMore() throws Exception {
            insertCompletedTasks(3);

            mockMvc.perform(get("/api/tasks/completed?limit=2"))
                    .andExpect(jsonPath("$.tasks", hasSize(2)))
                    .andExpect(jsonPath("$.tasks[0].title").value("完了 3"))
                    .andExpect(jsonPath("$.tasks[1].title").value("完了 2"))
                    .andExpect(jsonPath("$.hasMore").value(true));
        }

        @Test
        @DisplayName("ちょうど limit 件のときは，「続きなし」を返す")
        void reportsNoMoreWhenExactlyLimit() throws Exception {
            insertCompletedTasks(2);

            mockMvc.perform(get("/api/tasks/completed?limit=2"))
                    .andExpect(jsonPath("$.tasks", hasSize(2)))
                    .andExpect(jsonPath("$.hasMore").value(false));
        }

        @Test
        @DisplayName("前の返事のいちばん古い日時を before に付けると，重ならずに続きを返す")
        void returnsNextPageWithBefore() throws Exception {
            insertCompletedTasks(3);

            String body = mockMvc.perform(get("/api/tasks/completed?limit=2"))
                    .andReturn().getResponse().getContentAsString();
            // サーバーが返した文字列をそのまま送り返す．画面がするのと同じ使い方
            String oldest = JsonPath.read(body, "$.tasks[1].completedAt");

            mockMvc.perform(get("/api/tasks/completed").param("limit", "2").param("before", oldest))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.tasks", hasSize(1)))
                    .andExpect(jsonPath("$.tasks[0].title").value("完了 1"))
                    .andExpect(jsonPath("$.hasMore").value(false));
        }

        @Test
        @DisplayName("limit を省くと 30 件で区切る")
        void usesDefaultLimit() throws Exception {
            insertCompletedTasks(31);

            mockMvc.perform(get("/api/tasks/completed"))
                    .andExpect(jsonPath("$.tasks", hasSize(30)))
                    .andExpect(jsonPath("$.hasMore").value(true));
        }

        @Test
        @DisplayName("limit が 0 や 101 なら 400 を返す")
        void rejectsLimitOutOfRange() throws Exception {
            mockMvc.perform(get("/api/tasks/completed?limit=0"))
                    .andExpect(status().isBadRequest());
            mockMvc.perform(get("/api/tasks/completed?limit=101"))
                    .andExpect(status().isBadRequest());
        }
    }

    @Nested
    @DisplayName("POST /api/tasks")
    class CreateTask {

        @Test
        @DisplayName("締め切りつきのタスクを作り，採番された id を含めて未完了で返す")
        void createsTaskWithDeadline() throws Exception {
            mockMvc.perform(post("/api/tasks")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": "レポート", "description": "第 3 章まで",
                                     "minutes": 300, "deadline": "2026-06-10"}
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.id").value(1))
                    .andExpect(jsonPath("$.title").value("レポート"))
                    .andExpect(jsonPath("$.description").value("第 3 章まで"))
                    .andExpect(jsonPath("$.minutes").value(300))
                    .andExpect(jsonPath("$.deadline").value("2026-06-10"))
                    .andExpect(jsonPath("$.completedAt").value(nullValue()));

            mockMvc.perform(get("/api/tasks"))
                    .andExpect(jsonPath("$", hasSize(1)));
        }

        @Test
        @DisplayName("締め切りと補足は省略できる")
        void acceptsMissingDeadlineAndDescription() throws Exception {
            mockMvc.perform(post("/api/tasks")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": "読みかけの本", "minutes": 90}
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.deadline").value(nullValue()))
                    .andExpect(jsonPath("$.description").value(nullValue()));
        }

        @Test
        @DisplayName("今日より前の締め切りでも作れる")
        void acceptsPastDeadline() throws Exception {
            // テストの中の今日は 2026-06-03
            mockMvc.perform(post("/api/tasks")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": "出しそびれた書類", "minutes": 30, "deadline": "2026-06-01"}
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.deadline").value("2026-06-01"));
        }

        @Test
        @DisplayName("タスク名が空なら 400 を返し，何も作らない")
        void rejectsBlankTitle() throws Exception {
            mockMvc.perform(post("/api/tasks")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": " ", "minutes": 60}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.title").value("タスク名を入力してください"));

            assertThat(countTasks()).isZero();
        }

        @Test
        @DisplayName("見積もりが 0 分なら 400 を返す")
        void rejectsZeroMinutes() throws Exception {
            mockMvc.perform(post("/api/tasks")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": "レポート", "minutes": 0}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.minutes").value("見積もり時間は1分以上にしてください"));
        }

        @Test
        @DisplayName("見積もりが 6001 分なら 400 を返す")
        void rejectsMinutesOverLimit() throws Exception {
            mockMvc.perform(post("/api/tasks")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": "レポート", "minutes": 6001}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.minutes")
                            .value("見積もり時間は100時間（6000分）以内にしてください"));
        }

        @Test
        @DisplayName("見積もりが上限ちょうどの 6000 分なら作れる")
        void acceptsMinutesAtLimit() throws Exception {
            mockMvc.perform(post("/api/tasks")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": "卒論", "minutes": 6000}
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.minutes").value(6000));
        }
    }

    @Nested
    @DisplayName("PUT /api/tasks/{id}")
    class UpdateTask {

        @Test
        @DisplayName("タスク名・補足・見積もり・締め切りを書き換えて返す")
        void updatesContent() throws Exception {
            insertTask("レポート", "2026-06-10", null);

            mockMvc.perform(put("/api/tasks/1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": "レポート（再提出）", "description": "図を直す",
                                     "minutes": 120, "deadline": "2026-06-17"}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(1))
                    .andExpect(jsonPath("$.title").value("レポート（再提出）"))
                    .andExpect(jsonPath("$.description").value("図を直す"))
                    .andExpect(jsonPath("$.minutes").value(120))
                    .andExpect(jsonPath("$.deadline").value("2026-06-17"));
        }

        @Test
        @DisplayName("締め切りを省略して送ると，締め切りなしになる")
        void clearsDeadline() throws Exception {
            insertTask("レポート", "2026-06-10", null);

            mockMvc.perform(put("/api/tasks/1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": "レポート", "minutes": 60}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.deadline").value(nullValue()));
        }

        @Test
        @DisplayName("完了済みのタスクの内容を書き換えても，完了にした日時は変わらない")
        void keepsCompletedAt() throws Exception {
            insertTask("レポート", "2026-06-10", COMPLETED_AT);

            mockMvc.perform(put("/api/tasks/1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": "レポート（清書）", "minutes": 60, "deadline": "2026-06-10"}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.title").value("レポート（清書）"));

            // 返ってくる文字列の形（時刻帯の書き方）に頼らないよう，DB の値どうしを比べる
            assertThat(jdbcClient.sql("""
                    SELECT completed_at = CAST(:completedAt AS TIMESTAMPTZ) FROM tasks WHERE id = 1
                    """)
                    .param("completedAt", COMPLETED_AT)
                    .query(Boolean.class)
                    .single()).isTrue();
        }

        @Test
        @DisplayName("無い id なら 404 を返す")
        void returnsNotFoundForUnknownId() throws Exception {
            mockMvc.perform(put("/api/tasks/999")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": "レポート", "minutes": 60}
                                    """))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("タスク名が空なら 400 を返し，書き換えない")
        void rejectsBlankTitle() throws Exception {
            insertTask("レポート", "2026-06-10", null);

            mockMvc.perform(put("/api/tasks/1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": "", "minutes": 60}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.title").value("タスク名を入力してください"));

            mockMvc.perform(get("/api/tasks"))
                    .andExpect(jsonPath("$[0].title").value("レポート"));
        }
    }

    @Nested
    @DisplayName("PUT /api/tasks/{id}/completion")
    class CompleteTask {

        @Test
        @DisplayName("完了にすると，時刻帯つきの日時が入り，未完了の取得に出なくなる")
        void completesTask() throws Exception {
            insertTask("レポート", "2026-06-10", null);

            mockMvc.perform(put("/api/tasks/1/completion"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(1))
                    // 画面が端末の時計に直せるよう，末尾に時刻帯（Z か ±hh:mm）が付いていること
                    .andExpect(jsonPath("$.completedAt",
                            matchesPattern("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}.*(Z|[+-]\\d{2}:\\d{2})")));

            mockMvc.perform(get("/api/tasks"))
                    .andExpect(jsonPath("$", hasSize(0)));
        }

        @Test
        @DisplayName("すでに完了のタスクをもう一度完了にしても，最初の日時が残る")
        void keepsFirstCompletedAt() throws Exception {
            insertTask("レポート", "2026-06-10", null);

            String first = completedAtOf(mockMvc.perform(put("/api/tasks/1/completion"))
                    .andReturn());
            String second = completedAtOf(mockMvc.perform(put("/api/tasks/1/completion"))
                    .andExpect(status().isOk())
                    .andReturn());

            assertThat(second).isEqualTo(first);
        }

        @Test
        @DisplayName("完了にしても，タスク名・見積もり・締め切りは変わらない")
        void keepsContent() throws Exception {
            insertTask("レポート", "2026-06-10", null);

            mockMvc.perform(put("/api/tasks/1/completion"))
                    .andExpect(jsonPath("$.title").value("レポート"))
                    .andExpect(jsonPath("$.minutes").value(60))
                    .andExpect(jsonPath("$.deadline").value("2026-06-10"));
        }

        @Test
        @DisplayName("無い id なら 404 を返す")
        void returnsNotFoundForUnknownId() throws Exception {
            mockMvc.perform(put("/api/tasks/999/completion"))
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    @DisplayName("DELETE /api/tasks/{id}/completion")
    class UncompleteTask {

        @Test
        @DisplayName("未完了に戻すと，完了にした日時が消え，未完了の取得に出る")
        void uncompletesTask() throws Exception {
            insertTask("レポート", "2026-06-10", COMPLETED_AT);

            mockMvc.perform(delete("/api/tasks/1/completion"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(1))
                    .andExpect(jsonPath("$.completedAt").value(nullValue()));

            mockMvc.perform(get("/api/tasks"))
                    .andExpect(jsonPath("$", hasSize(1)));
        }

        @Test
        @DisplayName("すでに未完了のタスクを戻しても，200 でそのまま返す")
        void acceptsIncompleteTask() throws Exception {
            insertTask("レポート", "2026-06-10", null);

            mockMvc.perform(delete("/api/tasks/1/completion"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.completedAt").value(nullValue()));

            // タスクそのものを消していないこと
            assertThat(countTasks()).isEqualTo(1);
        }

        @Test
        @DisplayName("無い id なら 404 を返す")
        void returnsNotFoundForUnknownId() throws Exception {
            mockMvc.perform(delete("/api/tasks/999/completion"))
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    @DisplayName("DELETE /api/tasks/{id}")
    class DeleteTask {

        @Test
        @DisplayName("消すと 204 を返し，取得に出なくなる")
        void deletesTask() throws Exception {
            insertTask("レポート", "2026-06-10", null);

            mockMvc.perform(delete("/api/tasks/1"))
                    .andExpect(status().isNoContent());

            assertThat(countTasks()).isZero();
        }

        @Test
        @DisplayName("無い id なら 404 を返す")
        void returnsNotFoundForUnknownId() throws Exception {
            mockMvc.perform(delete("/api/tasks/999"))
                    .andExpect(status().isNotFound());
        }
    }

    /**
     * 開発用ユーザーのタスクを，API を通さずに1行入れる．見積もりは 60 分にする．
     *
     * @param deadline    締め切り（yyyy-MM-dd）．締め切りなしなら null
     * @param completedAt 完了にした日時（時刻帯つき）．未完了なら null
     */
    private void insertTask(String title, String deadline, String completedAt) {
        jdbcClient.sql("""
                INSERT INTO tasks (user_id, title, minutes, deadline, completed_at)
                VALUES (1, :title, 60,
                        CAST(:deadline AS DATE), CAST(:completedAt AS TIMESTAMPTZ))
                """)
                .param("title", title)
                .param("deadline", deadline)
                .param("completedAt", completedAt)
                .update();
    }

    /**
     * 完了済みのタスクを count 件入れる．タスク名は「完了 1」〜「完了 count」で，
     * 番号の大きいものほど後に完了にしたことにする（1 件めは 2026-01-01，以降 1 日ずつ後）．
     */
    private void insertCompletedTasks(int count) {
        for (int i = 1; i <= count; i++) {
            String completedAt = LocalDate.of(2026, 1, 1).plusDays(i - 1) + "T10:00:00+09:00";
            insertTask("完了 " + i, null, completedAt);
        }
    }

    /** 応答の本文から，完了にした日時の文字列を取り出す． */
    private static String completedAtOf(MvcResult result) throws Exception {
        return JsonPath.read(result.getResponse().getContentAsString(), "$.completedAt");
    }

    /** tasks の行数．完了済みも含めて数えるので，API の取得（未完了だけ）とは別に持つ． */
    private long countTasks() {
        return jdbcClient.sql("SELECT COUNT(*) FROM tasks")
                .query(Long.class)
                .single();
    }
}
