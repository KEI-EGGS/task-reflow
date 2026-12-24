package dev.keisuzuki.taskreflow.event;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * recurring_events テーブルの1行．「毎週◯曜 ◯時〜◯時」という予定の定義．
 *
 * <p>これ自体は特定の日付を持たない．日付を持つ実体は fixed_events に生成される．
 *
 * @param id             DB が採番した ID
 * @param userId         所有者．認証を入れるまではサーバー側の固定値が入る
 * @param title          予定の名前
 * @param description    補足．未入力なら null
 * @param dayOfWeek      曜日．0:日曜 〜 6:土曜（PostgreSQL の EXTRACT(DOW) と同じ）
 * @param startTime      開始時刻
 * @param endTime        終了時刻．startTime より後
 * @param generatedUntil この日まで実体を生成済み．まだ一度も生成していなければ null
 * @param createdAt      作成時刻．DB の DEFAULT now() が入れる
 */
public record RecurringEvent(
    long id,
    long userId,
    String title,
    String description,
    int dayOfWeek,

    // 指定しないと "09:00:00" と秒まで出て，画面の <input type="time"> の値（"09:00"）と形が揃わない
    @JsonFormat(pattern = "HH:mm")
    LocalTime startTime,

    @JsonFormat(pattern = "HH:mm")
    LocalTime endTime,

    LocalDate generatedUntil,
    LocalDateTime createdAt) {
}
