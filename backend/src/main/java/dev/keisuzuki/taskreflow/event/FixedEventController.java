package dev.keisuzuki.taskreflow.event;

import dev.keisuzuki.taskreflow.task.InvalidDateRangeException;
import dev.keisuzuki.taskreflow.web.InvalidTimeRangeException;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * 固定イベント（動かせない予定の実体）の取得・追加・更新・削除を受け付ける HTTP の窓口．
 */
@RestController
@RequestMapping("/api/fixed-events")
public class FixedEventController {

    /**
     * 認証を入れるまでの暫定の所有者．
     * ログイン機能を足すときは，ここをログイン中のユーザーの ID に差し替える．
     */
    private static final long DEV_USER_ID = 1L;

    private final FixedEventRepository fixedEventRepository;
    private final RecurringEventService recurringEventService;

    public FixedEventController(
            FixedEventRepository fixedEventRepository,
            RecurringEventService recurringEventService) {
        this.fixedEventRepository = fixedEventRepository;
        this.recurringEventService = recurringEventService;
    }

    /**
     * 指定した期間の固定イベントを，日付・開始時刻の順で返す．
     * 返す前に，繰り返しイベントの定義からこの期間の実体を生成する．
     * 定期的に生成するジョブを置かず，表示される期間だけをその場で作る．
     *
     * @param from 期間の開始（この日を含む）．yyyy-MM-dd 形式
     * @param to   期間の終了（この日を含む）．yyyy-MM-dd 形式
     * @throws InvalidDateRangeException from が to より後のとき
     */
    @GetMapping
    public List<FixedEvent> list(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        // SQL の BETWEEN は from > to のとき黙って0件を返す．
        // 呼び出し側の組み立てミスが「予定が無い」と見分けられなくなるので，ここで弾く
        if (from.isAfter(to)) {
            throw new InvalidDateRangeException(from, to);
        }
        recurringEventService.expandUntil(DEV_USER_ID, to);
        return fixedEventRepository.findByDateRange(DEV_USER_ID, from, to);
    }

    /**
     * 単発の固定イベントを1件追加し，DB が確定させた値を含めて返す．
     * 同じ日の他の予定と時間帯が重なっていても受け付ける．移動中に別の予定をこなすような，現実の重なりを入れられるようにするため．
     *
     * @throws InvalidTimeRangeException 終了が開始以前のとき
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public FixedEvent create(@Valid @RequestBody FixedEventRequest request) {
        requireEndAfterStart(request);
        return fixedEventRepository.insert(DEV_USER_ID, request);
    }

    /**
     * 固定イベントを1件，送られた内容に書き換えて返す．
     * 繰り返し由来の実体を指定すると，その日の1件だけが変わり，定義から切り離されて単発の予定になる．
     *
     * @throws InvalidTimeRangeException 終了が開始以前のとき
     * @throws EventNotFoundException    指定した ID の予定が無いとき
     */
    @PutMapping("/{id}")
    public FixedEvent update(@PathVariable long id, @Valid @RequestBody FixedEventRequest request) {
        requireEndAfterStart(request);
        return fixedEventRepository.update(DEV_USER_ID, id, request)
                .orElseThrow(() -> new EventNotFoundException(id));
    }

    /**
     * 固定イベントを1件削除する．返す本文は無い．
     * 繰り返し由来の実体を指定しても，その日の1件だけが消える（定義は残る）．
     *
     * @throws EventNotFoundException 指定した ID の予定が無いとき
     */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) {
        if (!fixedEventRepository.delete(DEV_USER_ID, id)) {
            throw new EventNotFoundException(id);
        }
    }

    /**
     * 終了が開始より後であることを確かめる．追加と更新の両方で使う．
     *
     * @throws InvalidTimeRangeException 終了が開始以前のとき
     */
    private static void requireEndAfterStart(FixedEventRequest request) {
        // 同じ時刻（長さ 0 の予定）も弾くので，isBefore ではなく「後でない」で判定する
        if (!request.endTime().isAfter(request.startTime())) {
            throw new InvalidTimeRangeException();
        }
    }
}
