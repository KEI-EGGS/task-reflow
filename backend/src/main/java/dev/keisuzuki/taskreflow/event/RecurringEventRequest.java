package dev.keisuzuki.taskreflow.event;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalTime;

/**
 * 繰り返しイベントを作成・更新するリクエストの本文．クライアントが決めてよい項目だけを持つ．
 * 作成と更新で項目も検証も同じなので，1つの型を両方で使う．
 *
 * <p>generatedUntil は受け取らない．どこまで実体を生成したかはサーバーが管理する．
 * 終了が開始より後であることは，2つの項目にまたがる条件なのでコントローラが検査する．
 *
 * @param title       予定の名前
 * @param description 補足．省略可（null）
 * @param dayOfWeek   曜日．0:日曜 〜 6:土曜
 * @param startTime   開始時刻．"HH:mm" 形式
 * @param endTime     終了時刻．"HH:mm" 形式
 */
public record RecurringEventRequest(
    @NotBlank(message = "予定の名前を入力してください")
    String title,

    String description,

    // int にすると，省略された本文が 0（日曜）として通ってしまう．Integer で受けて省略を検出する
    @NotNull(message = "曜日を選んでください")
    @Min(value = 0, message = "曜日は 0〜6 で指定してください")
    @Max(value = 6, message = "曜日は 0〜6 で指定してください")
    Integer dayOfWeek,

    @NotNull(message = "開始時刻を入力してください")
    LocalTime startTime,

    @NotNull(message = "終了時刻を入力してください")
    LocalTime endTime) {
}
