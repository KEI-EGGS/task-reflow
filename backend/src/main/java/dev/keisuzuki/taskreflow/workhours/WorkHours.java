package dev.keisuzuki.taskreflow.workhours;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalTime;

/**
 * user_work_hours テーブルの1行．ある曜日の「作業する時間帯」を表す．
 *
 * <p>user_id は持たない．1人のユーザーの分だけを返すので，応答に含めても使い道が無い．
 *
 * @param dayOfWeek 曜日．0:日曜 〜 6:土曜（PostgreSQL の EXTRACT(DOW) と同じ）
 * @param startTime 開始時刻
 * @param endTime   終了時刻．startTime より後
 */
public record WorkHours(
    int dayOfWeek,

    // 指定しないと "09:00:00" と秒まで出て，画面の <input type="time"> の値（"09:00"）と形が揃わない
    @JsonFormat(pattern = "HH:mm")
    LocalTime startTime,

    @JsonFormat(pattern = "HH:mm")
    LocalTime endTime) {
}
