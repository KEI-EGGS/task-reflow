package dev.keisuzuki.taskreflow.task;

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
