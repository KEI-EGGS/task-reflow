package dev.keisuzuki.taskreflow.workhours;

import java.time.LocalTime;
import java.util.List;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * user_work_hours テーブルへの読み書き．SQL を書くのはこのクラスだけに閉じる．
 */
@Repository
public class WorkHoursRepository {

    /** ResultSet の1行を WorkHours に移す．列名は user_work_hours テーブルの定義と一致させる． */
    private static final RowMapper<WorkHours> WORK_HOURS_MAPPER = (rs, rowNum) -> new WorkHours(
            rs.getInt("day_of_week"),
            rs.getObject("start_time", LocalTime.class),
            rs.getObject("end_time", LocalTime.class));

    private final JdbcClient jdbcClient;

    public WorkHoursRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    /**
     * 指定したユーザーの稼働時間を曜日順（0:日曜 が先頭）で返す．
     *
     * @return 設定済みの曜日だけを含むリスト．1件も無ければ空のリスト（null は返さない）
     */
    public List<WorkHours> findAll(long userId) {
        return jdbcClient.sql("""
                SELECT day_of_week, start_time, end_time
                  FROM user_work_hours
                 WHERE user_id = :userId
                 ORDER BY day_of_week
                """)
                .param("userId", userId)
                .query(WORK_HOURS_MAPPER)
                .list();
    }

    /**
     * ある曜日の稼働時間を登録する．既にあれば置き換える．
     * 「あるかどうか」を先に SELECT して分岐すると，2つの SQL の間に別の要求が割り込める．
     * 主キー (user_id, day_of_week) の衝突を DB に判定させ，1文で済ませる．
     *
     * @return 登録または置き換えた後の行
     */
    public WorkHours upsert(long userId, int dayOfWeek, WorkHoursUpsertRequest request) {
        return jdbcClient.sql("""
                INSERT INTO user_work_hours (user_id, day_of_week, start_time, end_time)
                VALUES (:userId, :dayOfWeek, :startTime, :endTime)
                ON CONFLICT (user_id, day_of_week)
                DO UPDATE SET start_time = EXCLUDED.start_time,
                              end_time = EXCLUDED.end_time
                RETURNING day_of_week, start_time, end_time
                """)
                .param("userId", userId)
                .param("dayOfWeek", dayOfWeek)
                .param("startTime", request.startTime())
                .param("endTime", request.endTime())
                .query(WORK_HOURS_MAPPER)
                .single();
    }

    /**
     * ある曜日の稼働時間を消し，未設定に戻す．
     * もともと未設定でも結果は同じ「未設定」なので，消した行数は返さない．
     */
    public void delete(long userId, int dayOfWeek) {
        jdbcClient.sql("""
                DELETE FROM user_work_hours
                 WHERE user_id = :userId AND day_of_week = :dayOfWeek
                """)
                .param("userId", userId)
                .param("dayOfWeek", dayOfWeek)
                .update();
    }
}
