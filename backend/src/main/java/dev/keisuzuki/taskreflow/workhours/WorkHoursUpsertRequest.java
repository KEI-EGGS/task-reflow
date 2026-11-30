package dev.keisuzuki.taskreflow.workhours;

import jakarta.validation.constraints.NotNull;
import java.time.LocalTime;

/**
 * 稼働時間の登録・置き換えリクエストの本文．曜日は URL のパスで受け取るので含めない．
 *
 * <p>終了が開始より後であることは，2つの項目にまたがる条件なのでここでは検査しない．
 * コントローラが検査する．
 *
 * @param startTime 開始時刻．"HH:mm" 形式
 * @param endTime   終了時刻．"HH:mm" 形式
 */
public record WorkHoursUpsertRequest(
    @NotNull(message = "開始時刻を入力してください")
    LocalTime startTime,

    @NotNull(message = "終了時刻を入力してください")
    LocalTime endTime) {
}
