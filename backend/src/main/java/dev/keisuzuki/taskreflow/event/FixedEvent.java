package dev.keisuzuki.taskreflow.event;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * fixed_events テーブルの1行．特定の日付・時刻に置かれた，動かせない予定の実体．
 *
 * <p>生成されるのは DB から読んだときだけなので，recurringEventId と description 以外は埋まっている前提で扱える．
 *
 * @param id               DB が採番した ID
 * @param userId           所有者．認証を入れるまではサーバー側の固定値が入る
 * @param title            予定の名前
 * @param description      補足．未入力なら null
 * @param recurringEventId 生成元の繰り返しイベントの ID．単発の予定なら null
 * @param date             予定の日付
 * @param startTime        開始時刻
 * @param endTime          終了時刻．startTime より後
 * @param createdAt        作成時刻．DB の DEFAULT now() が入れる
 */
public record FixedEvent(
    long id,
    long userId,
    String title,
    String description,
    // 単発のとき null を表せるよう，long ではなく Long にする
    Long recurringEventId,
    LocalDate date,

    // 指定しないと "09:00:00" と秒まで出て，画面の <input type="time"> の値（"09:00"）と形が揃わない
    @JsonFormat(pattern = "HH:mm")
    LocalTime startTime,

    @JsonFormat(pattern = "HH:mm")
    LocalTime endTime,

    LocalDateTime createdAt) {
}
