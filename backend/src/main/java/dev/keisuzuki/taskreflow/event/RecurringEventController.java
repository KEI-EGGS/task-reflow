package dev.keisuzuki.taskreflow.event;

import dev.keisuzuki.taskreflow.web.InvalidTimeRangeException;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * 繰り返しイベント（毎週の予定の定義）の取得・追加・更新・削除を受け付ける HTTP の窓口．
 */
@RestController
@RequestMapping("/api/recurring-events")
public class RecurringEventController {

    /**
     * 認証を入れるまでの暫定の所有者．
     * ログイン機能を足すときは，ここをログイン中のユーザーの ID に差し替える．
     */
    private static final long DEV_USER_ID = 1L;

    private final RecurringEventRepository recurringEventRepository;
    private final RecurringEventService recurringEventService;

    public RecurringEventController(
            RecurringEventRepository recurringEventRepository,
            RecurringEventService recurringEventService) {
        this.recurringEventRepository = recurringEventRepository;
        this.recurringEventService = recurringEventService;
    }

    /**
     * 繰り返しイベントの定義を，曜日・開始時刻の順で返す．
     */
    @GetMapping
    public List<RecurringEvent> list() {
        return recurringEventRepository.findAll(DEV_USER_ID);
    }

    /**
     * 繰り返しイベントの定義を1件追加し，DB が確定させた値を含めて返す．
     * ここでは実体を作らない．実体は，固定イベントを期間で取得したときにその期間のぶんだけ生成される．
     *
     * @throws InvalidTimeRangeException 終了が開始以前のとき
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RecurringEvent create(@Valid @RequestBody RecurringEventRequest request) {
        requireEndAfterStart(request);
        return recurringEventRepository.insert(DEV_USER_ID, request);
    }

    /**
     * 繰り返しイベントの定義を1件，送られた内容に書き換えて返す．
     * 今日以降の実体も新しい内容になる．今日より前の実体は変わらない．
     *
     * @throws InvalidTimeRangeException 終了が開始以前のとき
     * @throws EventNotFoundException    指定した ID の定義が無いとき
     */
    @PutMapping("/{id}")
    public RecurringEvent update(
            @PathVariable long id, @Valid @RequestBody RecurringEventRequest request) {
        requireEndAfterStart(request);
        return recurringEventService.update(DEV_USER_ID, id, request);
    }

    /**
     * 繰り返しイベントの定義を1件削除する．返す本文は無い．
     * 今日以降の実体も一緒に消える．今日より前の実体は，単発の予定として残る．
     *
     * @throws EventNotFoundException 指定した ID の定義が無いとき
     */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) {
        recurringEventService.delete(DEV_USER_ID, id);
    }

    /**
     * 終了が開始より後であることを確かめる．追加と更新の両方で使う．
     *
     * @throws InvalidTimeRangeException 終了が開始以前のとき
     */
    private static void requireEndAfterStart(RecurringEventRequest request) {
        // 同じ時刻（長さ 0 の予定）も弾くので，isBefore ではなく「後でない」で判定する
        if (!request.endTime().isAfter(request.startTime())) {
            throw new InvalidTimeRangeException();
        }
    }
}
