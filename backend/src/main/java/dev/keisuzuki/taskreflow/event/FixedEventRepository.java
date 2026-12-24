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
 * fixed_events テーブルへの読み書き．SQL を書くのはこのクラスだけに閉じる．
 */
@Repository
public class FixedEventRepository {

    /** ResultSet の1行を FixedEvent に移す．列名は fixed_events テーブルの定義と一致させる． */
    private static final RowMapper<FixedEvent> FIXED_EVENT_MAPPER = (rs, rowNum) -> new FixedEvent(
            rs.getLong("id"),
            rs.getLong("user_id"),
            rs.getString("title"),
            rs.getString("description"),
            // getLong は NULL を 0 にして返すので，単発と「ID が 0 の定義」を見分けられない．getObject で null のまま受ける
            rs.getObject("recurring_event_id", Long.class),
            rs.getObject("date", LocalDate.class),
            rs.getObject("start_time", LocalTime.class),
            rs.getObject("end_time", LocalTime.class),
            rs.getObject("created_at", LocalDateTime.class));

    private final JdbcClient jdbcClient;

    public FixedEventRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    /**
     * 指定したユーザーの，指定した期間の固定イベントを日付・開始時刻の順で返す．
     * 単発と繰り返し由来を区別せずに返す．from と to は両端を含む．
     *
     * @return 0件なら空のリスト（null は返さない）
     */
    public List<FixedEvent> findByDateRange(long userId, LocalDate from, LocalDate to) {
        return jdbcClient.sql("""
                SELECT id, user_id, title, description, recurring_event_id,
                       date, start_time, end_time, created_at
                  FROM fixed_events
                 WHERE user_id = :userId
                   AND date BETWEEN :from AND :to
                 ORDER BY date, start_time, id
                """)
                .param("userId", userId)
                .param("from", from)
                .param("to", to)
                .query(FIXED_EVENT_MAPPER)
                .list();
    }

    /**
     * 単発の固定イベントを1件追加し，DB が確定させた値を含めて返す．
     * recurring_event_id は列に書かないので NULL（単発）になる．
     */
    public FixedEvent insert(long userId, FixedEventRequest request) {
        return jdbcClient.sql("""
                INSERT INTO fixed_events (user_id, title, description, date, start_time, end_time)
                VALUES (:userId, :title, :description, :date, :startTime, :endTime)
                RETURNING id, user_id, title, description, recurring_event_id,
                          date, start_time, end_time, created_at
                """)
                .param("userId", userId)
                .param("title", request.title())
                .param("description", request.description())
                .param("date", request.date())
                .param("startTime", request.startTime())
                .param("endTime", request.endTime())
                .query(FIXED_EVENT_MAPPER)
                .single();
    }

    /**
     * 固定イベントを1件，送られた内容に書き換える．
     *
     * <p>繰り返し由来の実体だった場合は，同じ文で定義から切り離し，単発の予定にする．
     * 紐づけたままだと，後で定義を編集したときに，この1件に加えた変更が上書きされる．
     * 日付を変えたときに，同じ定義の別の実体と UNIQUE (recurring_event_id, date) で当たることも無くなる．
     * 単発の予定はもともと NULL なので，読んでから分岐せず，常に NULL を書く．
     *
     * <p>他人の予定を書き換えられないよう，id だけでなく user_id でも絞る．
     *
     * @return 書き換えた後の予定．該当する行が無ければ空
     */
    public Optional<FixedEvent> update(long userId, long id, FixedEventRequest request) {
        return jdbcClient.sql("""
                UPDATE fixed_events
                   SET title = :title, description = :description, date = :date,
                       start_time = :startTime, end_time = :endTime,
                       recurring_event_id = NULL
                 WHERE id = :id AND user_id = :userId
                RETURNING id, user_id, title, description, recurring_event_id,
                          date, start_time, end_time, created_at
                """)
                .param("title", request.title())
                .param("description", request.description())
                .param("date", request.date())
                .param("startTime", request.startTime())
                .param("endTime", request.endTime())
                .param("id", id)
                .param("userId", userId)
                .query(FIXED_EVENT_MAPPER)
                .optional();
    }

    /**
     * 繰り返しイベントの定義から，指定した日の実体を1件生成する．
     * 同じ定義・同じ日の実体が既にあれば何もしない．2つの要求が同じ週を同時に取得しても，
     * UNIQUE (recurring_event_id, date) が二重の生成を止め，エラーにもならない．
     */
    public void insertGenerated(RecurringEvent definition, LocalDate date) {
        jdbcClient.sql("""
                INSERT INTO fixed_events (user_id, title, description, recurring_event_id,
                                          date, start_time, end_time)
                VALUES (:userId, :title, :description, :recurringEventId,
                        :date, :startTime, :endTime)
                ON CONFLICT (recurring_event_id, date) DO NOTHING
                """)
                .param("userId", definition.userId())
                .param("title", definition.title())
                .param("description", definition.description())
                .param("recurringEventId", definition.id())
                .param("date", date)
                .param("startTime", definition.startTime())
                .param("endTime", definition.endTime())
                .update();
    }

    /**
     * 指定した定義から生成された実体のうち，today より前のものを定義から切り離す．
     * 切り離した実体は単発の予定として残る．定義を消しても，過去に実際にあった予定の記録は消さないため．
     *
     * @param recurringEventId 生成元の定義の ID
     * @param today            この日より前（この日を含まない）を切り離す
     */
    public void detachGeneratedBefore(long userId, long recurringEventId, LocalDate today) {
        jdbcClient.sql("""
                UPDATE fixed_events
                   SET recurring_event_id = NULL
                 WHERE recurring_event_id = :recurringEventId
                   AND user_id = :userId
                   AND date < :today
                """)
                .param("recurringEventId", recurringEventId)
                .param("userId", userId)
                .param("today", today)
                .update();
    }

    /**
     * 指定した定義から生成された実体のうち，today 以降のものを，定義の新しい内容に書き換える．
     * 書き換えるのは名前・補足・開始・終了だけで，日付は変えない．曜日が変わらない編集で使う．
     *
     * <p>今ある行をその場で書き換えるので，利用者が1件だけ消した日は消えたまま残る．
     * 定義から切り離された実体は recurring_event_id が NULL なので，対象に入らない．
     *
     * @param recurringEventId 生成元の定義の ID
     * @param today            この日以降（この日を含む）を書き換える
     */
    public void updateGeneratedFrom(
            long userId, long recurringEventId, LocalDate today, RecurringEventRequest request) {
        jdbcClient.sql("""
                UPDATE fixed_events
                   SET title = :title, description = :description,
                       start_time = :startTime, end_time = :endTime
                 WHERE recurring_event_id = :recurringEventId
                   AND user_id = :userId
                   AND date >= :today
                """)
                .param("title", request.title())
                .param("description", request.description())
                .param("startTime", request.startTime())
                .param("endTime", request.endTime())
                .param("recurringEventId", recurringEventId)
                .param("userId", userId)
                .param("today", today)
                .update();
    }

    /**
     * 指定した定義から生成された実体のうち，today 以降のものを削除する．
     *
     * @param recurringEventId 生成元の定義の ID
     * @param today            この日以降（この日を含む）を削除する
     */
    public void deleteGeneratedFrom(long userId, long recurringEventId, LocalDate today) {
        jdbcClient.sql("""
                DELETE FROM fixed_events
                 WHERE recurring_event_id = :recurringEventId
                   AND user_id = :userId
                   AND date >= :today
                """)
                .param("recurringEventId", recurringEventId)
                .param("userId", userId)
                .param("today", today)
                .update();
    }

    /**
     * 固定イベントを1件削除する．繰り返し由来の実体でも，その1件だけを消し，定義には触らない．
     * 他人の予定を消せないよう，id だけでなく user_id でも絞る．
     *
     * @return 削除できたら true．該当する行が無ければ false
     */
    public boolean delete(long userId, long id) {
        int rows = jdbcClient.sql("""
                DELETE FROM fixed_events
                 WHERE id = :id AND user_id = :userId
                """)
                .param("id", id)
                .param("userId", userId)
                .update();
        return rows == 1;
    }
}
