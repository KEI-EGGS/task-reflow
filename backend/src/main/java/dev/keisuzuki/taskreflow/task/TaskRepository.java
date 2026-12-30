package dev.keisuzuki.taskreflow.task;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * tasks テーブルへの読み書き．SQL を書くのはこのクラスだけに閉じる．
 */
@Repository
public class TaskRepository {

    /** ResultSet の1行を Task に移す．列名は tasks テーブルの定義と一致させる． */
    private static final RowMapper<Task> TASK_MAPPER = (rs, rowNum) -> new Task(
            rs.getLong("id"),
            rs.getLong("user_id"),
            rs.getString("title"),
            rs.getString("description"),
            rs.getInt("minutes"),
            rs.getObject("deadline", LocalDate.class),
            rs.getObject("completed_at", OffsetDateTime.class),
            rs.getObject("created_at", LocalDateTime.class));

    private final JdbcClient jdbcClient;

    public TaskRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    /**
     * 指定したユーザーの，未完了のタスクをすべて返す．
     * 完了済みは返さない．完了済みは増え続けるので，別の口で少しずつ取る．
     * 並べ方（締め切りの早い順）は画面が決めるので，ここでは登録順（id 順）にとどめる．
     * 画面は追加や編集のあとに取り直さず手元で並べ直すので，並べ方を 2 か所に持たない．
     *
     * @return 0件なら空のリスト（null は返さない）
     */
    public List<Task> findIncomplete(long userId) {
        return jdbcClient.sql("""
                SELECT id, user_id, title, description, minutes,
                       deadline, completed_at, created_at
                  FROM tasks
                 WHERE user_id = :userId
                   AND completed_at IS NULL
                 ORDER BY id
                """)
                .param("userId", userId)
                .query(TASK_MAPPER)
                .list();
    }

    /**
     * 指定したユーザーの完了済みのタスクを，完了にした日時の新しい順に返す．
     * before を渡すと，それより前に完了にしたものだけを返す．
     * 画面は，出している中でいちばん古い日時を before にして続きを取る．
     * 「何件めから」で続きを取る形と違い，取っている間に別のタスクが完了になっても，
     * 同じ行が 2 回出たり，抜けたりしない．
     *
     * @param before この日時より前に完了にしたものに絞る．絞らないなら null
     * @param limit  返す件数の上限
     * @return 0件なら空のリスト（null は返さない）
     */
    public List<Task> findCompleted(long userId, OffsetDateTime before, int limit) {
        return jdbcClient.sql("""
                SELECT id, user_id, title, description, minutes,
                       deadline, completed_at, created_at
                  FROM tasks
                 WHERE user_id = :userId
                   AND completed_at IS NOT NULL
                   AND (CAST(:before AS TIMESTAMPTZ) IS NULL
                        OR completed_at < CAST(:before AS TIMESTAMPTZ))
                 ORDER BY completed_at DESC, id DESC
                 LIMIT :limit
                """)
                .param("userId", userId)
                .param("before", before)
                .param("limit", limit)
                .query(TASK_MAPPER)
                .list();
    }

    /**
     * タスクを1件追加し，DB が確定させた値を含めて返す．
     * 追加した時点では未完了なので，completed_at には何も入れない（NULL のまま）．
     */
    public Task insert(long userId, TaskRequest request) {
        return jdbcClient.sql("""
                INSERT INTO tasks (user_id, title, description, minutes, deadline)
                VALUES (:userId, :title, :description, :minutes, :deadline)
                RETURNING id, user_id, title, description, minutes,
                          deadline, completed_at, created_at
                """)
                .param("userId", userId)
                .param("title", request.title())
                .param("description", request.description())
                .param("minutes", request.minutes())
                .param("deadline", request.deadline())
                .query(TASK_MAPPER)
                .single();
    }

    /**
     * タスクの内容を1件書き換え，書き換えた後の値を返す．
     * completed_at には触らない．完了済みのタスクの名前や締め切りを直しても，完了のまま残る．
     * 他人のタスクを書き換えられないよう，id だけでなく user_id でも絞る．
     *
     * @return 書き換えた後のタスク．該当する行が無ければ空
     */
    public Optional<Task> update(long userId, long id, TaskRequest request) {
        return jdbcClient.sql("""
                UPDATE tasks
                   SET title = :title, description = :description,
                       minutes = :minutes, deadline = :deadline
                 WHERE id = :id AND user_id = :userId
                RETURNING id, user_id, title, description, minutes,
                          deadline, completed_at, created_at
                """)
                .param("title", request.title())
                .param("description", request.description())
                .param("minutes", request.minutes())
                .param("deadline", request.deadline())
                .param("id", id)
                .param("userId", userId)
                .query(TASK_MAPPER)
                .optional();
    }

    /**
     * タスクを完了にし，完了にした後の値を返す．
     * すでに完了しているタスクに対して呼んでも，最初に完了にした日時を残す．
     * 画面の二度押しや通信のやり直しで同じ要求が 2 回届いても，日時が後ろへずれない．
     * 日時は DB の時計で入れる．クライアントから受け取ると，端末の時計のずれがそのまま記録に残る．
     *
     * @return 完了にした後のタスク．該当する行が無ければ空
     */
    public Optional<Task> complete(long userId, long id) {
        return jdbcClient.sql("""
                UPDATE tasks
                   SET completed_at = COALESCE(completed_at, now())
                 WHERE id = :id AND user_id = :userId
                RETURNING id, user_id, title, description, minutes,
                          deadline, completed_at, created_at
                """)
                .param("id", id)
                .param("userId", userId)
                .query(TASK_MAPPER)
                .optional();
    }

    /**
     * タスクを未完了に戻し，戻した後の値を返す．
     * すでに未完了のタスクに対して呼んでも，そのまま返す．
     *
     * @return 未完了に戻した後のタスク．該当する行が無ければ空
     */
    public Optional<Task> uncomplete(long userId, long id) {
        return jdbcClient.sql("""
                UPDATE tasks
                   SET completed_at = NULL
                 WHERE id = :id AND user_id = :userId
                RETURNING id, user_id, title, description, minutes,
                          deadline, completed_at, created_at
                """)
                .param("id", id)
                .param("userId", userId)
                .query(TASK_MAPPER)
                .optional();
    }

    /**
     * タスクを1件削除する．
     * 他人のタスクを消せないよう，id だけでなく user_id でも絞る．
     *
     * @return 削除できたら true．該当する行が無ければ false
     */
    public boolean delete(long userId, long id) {
        int rows = jdbcClient.sql("""
                DELETE FROM tasks
                 WHERE id = :id AND user_id = :userId
                """)
                .param("id", id)
                .param("userId", userId)
                .update();
        return rows == 1;
    }
}
