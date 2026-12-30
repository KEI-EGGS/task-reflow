package dev.keisuzuki.taskreflow.task;

import java.util.List;

/**
 * 完了済みのタスクの，1 回ぶんの返事．
 * 完了済みは増え続けるので，一度に全部は返さず，新しい順に決まった件数ずつ返す．
 *
 * @param tasks   完了にした日時の新しい順に並んだタスク
 * @param hasMore これより前に完了にしたタスクが，まだあるかどうか．
 *                画面はこれを見て，続きを読み込む操作を出すかどうかを決める
 */
public record CompletedTasksPage(List<Task> tasks, boolean hasMore) {

    /**
     * 欲しい件数より 1 件多く読んだ結果から，1 回ぶんの返事を組み立てる．
     * 多く読めた 1 件は「続きがある」ことの印として使い，返事には入れない．
     * 続きがあるかを数えるための問い合わせを，別に発行しなくて済む．
     *
     * @param rows  新しい順に，最大で limit + 1 件を読んだ結果
     * @param limit 1 回に返す件数
     */
    public static CompletedTasksPage of(List<Task> rows, int limit) {
        // limit より多く読めたなら続きがある．先頭の limit 件だけを返事に入れる
        if (rows.size() > limit) {
            return new CompletedTasksPage(rows.subList(0, limit), true);
        }
        return new CompletedTasksPage(rows, false);
    }
}
