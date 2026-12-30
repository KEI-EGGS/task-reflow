package dev.keisuzuki.taskreflow.task;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;

/**
 * tasks テーブルの1行．DB から読み出した値をそのまま持つ．
 *
 * <p>完了かどうかを表す項目は持たない．completedAt が null なら未完了，値があれば完了．
 * 状態の項目を別に持つと，完了なのに日時が無い，という食い違った行を作れてしまう．
 *
 * @param id          DB が採番した ID
 * @param userId      所有者．認証を入れるまではサーバー側の固定値が入る
 * @param title       タスク名
 * @param description 補足．未入力なら null
 * @param minutes     見積もり時間（分）
 * @param deadline    締め切りの日付．締め切りなしなら null
 * @param completedAt 完了にした日時．未完了なら null．
 *                    画面が端末の時計で月を決められるよう，時刻帯つきで持つ
 * @param createdAt   作成時刻．DB の DEFAULT now() が入れる
 */
public record Task(
    long id,
    long userId,
    String title,
    String description,
    int minutes,
    LocalDate deadline,
    OffsetDateTime completedAt,
    LocalDateTime createdAt) {
}
