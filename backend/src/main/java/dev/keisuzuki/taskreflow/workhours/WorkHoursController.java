package dev.keisuzuki.taskreflow.workhours;

import dev.keisuzuki.taskreflow.web.InvalidDayOfWeekException;
import dev.keisuzuki.taskreflow.web.InvalidTimeRangeException;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * 曜日ごとの稼働時間の取得・登録・解除を受け付ける HTTP の窓口．
 */
@RestController
@RequestMapping("/api/work-hours")
public class WorkHoursController {

    /**
     * 認証を入れるまでの暫定の所有者．
     * ログイン機能を足すときは，ここをログイン中のユーザーの ID に差し替える．
     */
    private static final long DEV_USER_ID = 1L;

    private final WorkHoursRepository workHoursRepository;

    public WorkHoursController(WorkHoursRepository workHoursRepository) {
        this.workHoursRepository = workHoursRepository;
    }

    /**
     * 設定済みの稼働時間を曜日順で返す．未設定の曜日は含まれない．
     */
    @GetMapping
    public List<WorkHours> list() {
        return workHoursRepository.findAll(DEV_USER_ID);
    }

    /**
     * ある曜日の稼働時間を登録する．既にあれば置き換える．
     *
     * @param dayOfWeek 曜日．0:日曜 〜 6:土曜
     * @throws InvalidDayOfWeekException dayOfWeek が 0〜6 の外のとき
     * @throws InvalidTimeRangeException 終了が開始以前のとき
     */
    @PutMapping("/{dayOfWeek}")
    public WorkHours upsert(
            @PathVariable int dayOfWeek,
            @Valid @RequestBody WorkHoursUpsertRequest request) {
        requireValidDayOfWeek(dayOfWeek);
        // 同じ時刻（長さ 0 の枠）も弾くので，isBefore ではなく「後でない」で判定する
        if (!request.endTime().isAfter(request.startTime())) {
            throw new InvalidTimeRangeException();
        }
        return workHoursRepository.upsert(DEV_USER_ID, dayOfWeek, request);
    }

    /**
     * ある曜日の稼働時間を解除し，未設定に戻す．もともと未設定でも成功として扱う．返す本文は無い．
     *
     * @param dayOfWeek 曜日．0:日曜 〜 6:土曜
     * @throws InvalidDayOfWeekException dayOfWeek が 0〜6 の外のとき
     */
    @DeleteMapping("/{dayOfWeek}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable int dayOfWeek) {
        requireValidDayOfWeek(dayOfWeek);
        workHoursRepository.delete(DEV_USER_ID, dayOfWeek);
    }

    /**
     * 曜日が 0〜6 に収まっていなければ例外を投げる．
     * DB にも CHECK 制約があるが，そこまで行くと 500 になり，呼び出し側が原因を読み取れない．
     */
    private static void requireValidDayOfWeek(int dayOfWeek) {
        if (dayOfWeek < 0 || dayOfWeek > 6) {
            throw new InvalidDayOfWeekException(dayOfWeek);
        }
    }
}
