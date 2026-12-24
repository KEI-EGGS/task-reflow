package dev.keisuzuki.taskreflow.event;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * 単発の固定イベントを作成・更新するリクエストの本文．クライアントが決めてよい項目だけを持つ．
 * 作成と更新で項目も検証も同じなので，1つの型を両方で使う．
 *
 * <p>recurringEventId は受け取らない．繰り返しの定義との紐づけはサーバーが管理する．
 * 終了が開始より後であることは，2つの項目にまたがる条件なのでコントローラが検査する．
 *
 * @param title       予定の名前
 * @param description 補足．省略可（null）
 * @param date        予定の日付
 * @param startTime   開始時刻．"HH:mm" 形式
 * @param endTime     終了時刻．"HH:mm" 形式
 */
public record FixedEventRequest(
    @NotBlank(message = "予定の名前を入力してください")
    String title,

    String description,

    @NotNull(message = "日付を選んでください")
    LocalDate date,

    @NotNull(message = "開始時刻を入力してください")
    LocalTime startTime,

    @NotNull(message = "終了時刻を入力してください")
    LocalTime endTime) {
}
