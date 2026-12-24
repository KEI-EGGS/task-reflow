package dev.keisuzuki.taskreflow.event;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * recurring_events テーブルへの読み書き．SQL を書くのはこのクラスだけに閉じる．
 */
@Repository
public class RecurringEventRepository {

    /** ResultSet の1行を RecurringEvent に移す．列名は recurring_events テーブルの定義と一致させる． */
    private static final RowMapper<RecurringEvent> RECURRING_EVENT_MAPPER = (rs, rowNum) -> new RecurringEvent(
            rs.getLong("id"),
            rs.getLong("user_id"),
            rs.getString("title"),
            rs.getString("description"),
            rs.getInt("day_of_week"),
            rs.getObject("start_time", LocalTime.class),
            rs.getObject("end_time", LocalTime.class),
            rs.getObject("generated_until", LocalDate.class),
            rs.getObject("created_at", LocalDateTime.class));

    private final JdbcClient jdbcClient;

    public RecurringEventRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    /**
     * 指定したユーザーの繰り返しイベントの定義を，曜日（0:日曜 が先頭）・開始時刻の順で返す．
     *
     * @return 0件なら空のリスト（null は返さない）
     */
    public List<RecurringEvent> findAll(long userId) {
        return jdbcClient.sql("""
                SELECT id, user_id, title, description, day_of_week,
                       start_time, end_time, generated_until, created_at
                  FROM recurring_events
                 WHERE user_id = :userId
                 ORDER BY day_of_week, start_time, id
                """)
                .param("userId", userId)
                .query(RECURRING_EVENT_MAPPER)
                .list();
    }

    /**
     * 繰り返しイベントの定義を1件返す．
     * 他人の定義を読めないよう，id だけでなく user_id でも絞る．
     *
     * @return 該当する定義．無ければ空
     */
    public Optional<RecurringEvent> findById(long userId, long id) {
        return jdbcClient.sql("""
                SELECT id, user_id, title, description, day_of_week,
                       start_time, end_time, generated_until, created_at
                  FROM recurring_events
                 WHERE id = :id AND user_id = :userId
                """)
                .param("id", id)
                .param("userId", userId)
                .query(RECURRING_EVENT_MAPPER)
                .optional();
    }

    /**
     * 繰り返しイベントの定義を1件追加し，DB が確定させた値を含めて返す．
     * generated_until は列に書かないので NULL（実体を未生成）で始まる．
     */
    public RecurringEvent insert(long userId, RecurringEventRequest request) {
        return jdbcClient.sql("""
                INSERT INTO recurring_events (user_id, title, description, day_of_week, start_time, end_time)
                VALUES (:userId, :title, :description, :dayOfWeek, :startTime, :endTime)
                RETURNING id, user_id, title, description, day_of_week,
                          start_time, end_time, generated_until, created_at
                """)
                .param("userId", userId)
                .param("title", request.title())
                .param("description", request.description())
                .param("dayOfWeek", request.dayOfWeek())
                .param("startTime", request.startTime())
                .param("endTime", request.endTime())
                .query(RECURRING_EVENT_MAPPER)
                .single();
    }

    /**
     * 繰り返しイベントの定義を1件，送られた内容に書き換える．
     * 書き換えるのは定義だけで，生成済みの実体には触らない．
     * generated_until も変えない．どこまで実体を生成したかは，内容とは別に管理する．
     * 他人の定義を書き換えられないよう，id だけでなく user_id でも絞る．
     *
     * @return 書き換えた後の定義．該当する行が無ければ空
     */
    public Optional<RecurringEvent> update(long userId, long id, RecurringEventRequest request) {
        return jdbcClient.sql("""
                UPDATE recurring_events
                   SET title = :title, description = :description, day_of_week = :dayOfWeek,
                       start_time = :startTime, end_time = :endTime
                 WHERE id = :id AND user_id = :userId
                RETURNING id, user_id, title, description, day_of_week,
                          start_time, end_time, generated_until, created_at
                """)
                .param("title", request.title())
                .param("description", request.description())
                .param("dayOfWeek", request.dayOfWeek())
                .param("startTime", request.startTime())
                .param("endTime", request.endTime())
                .param("id", id)
                .param("userId", userId)
                .query(RECURRING_EVENT_MAPPER)
                .optional();
    }

    /**
     * 指定したユーザーの定義のうち，まだ to まで実体を生成していないものを返す．
     * 一度も生成していない定義（generated_until が NULL）も含む．
     */
    public List<RecurringEvent> findNotGeneratedUntil(long userId, LocalDate to) {
        return jdbcClient.sql("""
                SELECT id, user_id, title, description, day_of_week,
                       start_time, end_time, generated_until, created_at
                  FROM recurring_events
                 WHERE user_id = :userId
                   AND (generated_until IS NULL OR generated_until < :to)
                 ORDER BY id
                """)
                .param("userId", userId)
                .param("to", to)
                .query(RECURRING_EVENT_MAPPER)
                .list();
    }

    /**
     * 「この日まで実体を生成済み」の印を to まで進める．
     * 同じ定義を2つの要求が同時に展開したとき，遅く終わった側が印を手前に戻さないよう，
     * 今の値より先の日付のときだけ書き換える．
     */
    public void advanceGeneratedUntil(long id, LocalDate to) {
        jdbcClient.sql("""
                UPDATE recurring_events
                   SET generated_until = :to
                 WHERE id = :id
                   AND (generated_until IS NULL OR generated_until < :to)
                """)
                .param("to", to)
                .param("id", id)
                .update();
    }

    /**
     * 「この日まで実体を生成済み」の印を yesterday にする．次に実体を生成するとき，起点が今日になる．
     * 曜日を変えた定義について，今日以降の実体を新しい曜日で作り直させるために使う．
     *
     * <p>印が yesterday より前だった定義も yesterday にする．その間の過去の日に，
     * 新しい曜日の実体を作らせないため．
     * 一度も生成していない定義（NULL）は NULL のままにする．作り直す実体がまだ無く，起点はもともと今日．
     *
     * @param yesterday 今日の前の日
     */
    public void rewindGeneratedUntil(long id, LocalDate yesterday) {
        jdbcClient.sql("""
                UPDATE recurring_events
                   SET generated_until = :yesterday
                 WHERE id = :id
                   AND generated_until IS NOT NULL
                """)
                .param("yesterday", yesterday)
                .param("id", id)
                .update();
    }

    /**
     * 繰り返しイベントの定義を1件削除する．
     * この定義から生成された実体が fixed_events に残っていると，外部キー制約で失敗する．
     * 他人の定義を消せないよう，id だけでなく user_id でも絞る．
     *
     * @return 削除できたら true．該当する行が無ければ false
     */
    public boolean delete(long userId, long id) {
        int rows = jdbcClient.sql("""
                DELETE FROM recurring_events
                 WHERE id = :id AND user_id = :userId
                """)
                .param("id", id)
                .param("userId", userId)
                .update();
        return rows > 0;
    }
}
