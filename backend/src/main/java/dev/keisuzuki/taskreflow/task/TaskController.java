package dev.keisuzuki.taskreflow.task;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.OffsetDateTime;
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
 * タスクの取得・作成・更新・削除と，完了の切り替えを受け付ける HTTP の窓口．
 */
@RestController
@RequestMapping("/api/tasks")
public class TaskController {

    /**
     * 認証を入れるまでの暫定の所有者．
     * ログイン機能を足すときは，ここをログイン中のユーザーの ID に差し替える．
     */
    private static final long DEV_USER_ID = 1L;

    private final TaskRepository taskRepository;

    public TaskController(TaskRepository taskRepository) {
        this.taskRepository = taskRepository;
    }

    /**
     * 未完了のタスクをすべて返す．完了済みは含めない．
     */
    @GetMapping
    public List<Task> listIncomplete() {
        return taskRepository.findIncomplete(DEV_USER_ID);
    }

    /**
     * 完了済みのタスクを，完了にした日時の新しい順に，決まった件数ずつ返す．
     * 続きは，前の返事の中でいちばん古い completedAt を before に付けて取る．
     *
     * @param before この日時より前に完了にしたものに絞る．時刻帯つきの日時（例：2026-10-12T05:30:00Z）．
     *               省くと，いちばん新しいものから返す
     * @param limit  1 回に返す件数．省くと 30
     */
    @GetMapping("/completed")
    public CompletedTasksPage listCompleted(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime before,
            @RequestParam(defaultValue = "30")
            @Min(1) @Max(100) int limit) {
        // 続きがあるかを知るために 1 件多く読む．多かった 1 件は CompletedTasksPage.of が切り落とす
        List<Task> rows = taskRepository.findCompleted(DEV_USER_ID, before, limit + 1);
        return CompletedTasksPage.of(rows, limit);
    }

    /**
     * タスクを1件追加し，DB が確定させた値を含めて返す．
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Task create(@Valid @RequestBody TaskRequest request) {
        return taskRepository.insert(DEV_USER_ID, request);
    }

    /**
     * タスクの内容を1件書き換え，書き換えた後の値を返す．完了かどうかは変えない．
     *
     * @throws TaskNotFoundException 指定した ID のタスクが無いとき
     */
    @PutMapping("/{id}")
    public Task update(@PathVariable long id, @Valid @RequestBody TaskRequest request) {
        return taskRepository.update(DEV_USER_ID, id, request)
                .orElseThrow(() -> new TaskNotFoundException(id));
    }

    /**
     * タスクを完了にし，完了にした後の値を返す．すでに完了なら，そのまま返す．
     * 内容の書き換え（PUT /{id}）と口を分けてあるので，本文は受け取らない．
     *
     * @throws TaskNotFoundException 指定した ID のタスクが無いとき
     */
    @PutMapping("/{id}/completion")
    public Task complete(@PathVariable long id) {
        return taskRepository.complete(DEV_USER_ID, id)
                .orElseThrow(() -> new TaskNotFoundException(id));
    }

    /**
     * タスクを未完了に戻し，戻した後の値を返す．すでに未完了なら，そのまま返す．
     * 戻した後のタスクを画面がそのまま一覧に足せるよう，本文なしの 204 ではなく 200 で返す．
     *
     * @throws TaskNotFoundException 指定した ID のタスクが無いとき
     */
    @DeleteMapping("/{id}/completion")
    public Task uncomplete(@PathVariable long id) {
        return taskRepository.uncomplete(DEV_USER_ID, id)
                .orElseThrow(() -> new TaskNotFoundException(id));
    }

    /**
     * タスクを1件削除する．返す本文は無い．
     *
     * @throws TaskNotFoundException 指定した ID のタスクが無いとき
     */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) {
        if (!taskRepository.delete(DEV_USER_ID, id)) {
            throw new TaskNotFoundException(id);
        }
    }
}
