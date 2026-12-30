package dev.keisuzuki.taskreflow.task;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import java.time.LocalDate;

/**
 * タスクの作成と更新で共通のリクエスト本文．クライアントが決めてよい項目だけを持つ．
 *
 * <p>完了にした日時は受け取らない．内容の書き換えと完了の切り替えを同じ本文で受けると，
 * 編集の画面が古い状態を送って完了を巻き戻せてしまうため，完了は別の口で受ける．
 * 更新では省略された項目を null として扱うので，クライアントは変えない項目も現在の値を入れて送る．
 *
 * @param title       タスク名
 * @param description 補足．省略可（null）
 * @param minutes     見積もり時間（分）
 * @param deadline    締め切りの日付．省略可（null なら締め切りなし）
 */
public record TaskRequest(
    @NotBlank(message = "タスク名を入力してください")
    String title,

    String description,

    @Positive(message = "見積もり時間は1分以上にしてください")
    @Max(value = 6000, message = "見積もり時間は100時間（6000分）以内にしてください")
    int minutes,

    LocalDate deadline) {
}
