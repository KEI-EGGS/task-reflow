import { useEffect, useState } from 'react'
import {
  createTask,
  deleteTask,
  fetchIncompleteTasks,
  updateTask,
  type Task,
} from '../../api/tasks'
import { useSnackbar } from '../../contexts/SnackbarProvider'
import { sortIncompleteTasks } from '../../functions/taskList'
import Button from '../Common/Button'
import Modal from '../Common/Modal'
import TaskForm from './TaskForm'
import { EMPTY_TASK_FORM_VALUES, toTaskFormValues } from './taskFormValues'
import TaskRow from './TaskRow'
import './TaskListPage.css'

type Props = {
  /** 今日の日付．yyyy-MM-dd */
  today: string
  onBack: () => void
}

/** タスクの一覧の画面．未完了のタスクを，締め切りの早い順に出す */
function TaskListPage({ today, onBack }: Props) {
  // 未完了のタスク．null は，まだ取れていないことを表す．0件（空の配列）と区別する
  const [tasks, setTasks] = useState<Task[] | null>(null)
  const [error, setError] = useState<string | null>(null)
  // 追加のモーダルを開いているか
  const [adding, setAdding] = useState(false)
  // 編集のモーダルで開いているタスク．閉じている間は null
  const [editing, setEditing] = useState<Task | null>(null)
  const snackbar = useSnackbar()

  useEffect(() => {
    // 応答が返る前に画面を離れた場合に，state を触らないための印
    let current = true
    fetchIncompleteTasks()
      .then((fetched) => {
        if (current) setTasks(fetched)
      })
      .catch((e: Error) => {
        if (current) setError(e.message)
      })
    return () => {
      current = false
    }
  }, [])

  /**
   * 追加に成功したときの反映．配列に足してモーダルを閉じ，通知で知らせる．
   * 足す位置は決めない．締め切りの順に並べるのは，描くときに sortIncompleteTasks が行う
   */
  function handleCreated(created: Task) {
    // 取得が済むまでは追加のボタンが出ないので，null のまま呼ばれることはない．型から null を外すための確認
    if (!tasks) return
    setTasks([...tasks, created])
    setAdding(false)
    snackbar.show(`「${created.title}」を追加しました`)
  }

  /**
   * 更新に成功したときの反映．同じ id のタスクを差し替えてモーダルを閉じ，通知で知らせる．
   * 締め切りが変わったときの並べ直しは，描くときに sortIncompleteTasks が行う
   */
  function handleUpdated(updated: Task) {
    // 取得が済むまでは行が出ないので，null のまま呼ばれることはない．型から null を外すための確認
    if (!tasks) return
    setTasks(tasks.map((t) => (t.id === updated.id ? updated : t)))
    setEditing(null)
    snackbar.show(`「${updated.title}」を更新しました`)
  }

  /**
   * 編集のモーダルで「削除」が押されたとき．確かめてから削除し，通ったら一覧から外す．
   * 確かめでやめたときは，モーダルを開いたままにする．
   * 削除を始めたらモーダルは閉じ，通っても失敗しても，結果を通知で知らせる
   */
  async function handleDelete(task: Task) {
    const ok = window.confirm(`「${task.title}」を削除しますか？`)
    if (!ok) return
    setEditing(null)
    try {
      await deleteTask(task.id)
      // 通信を待つ間に一覧が変わっていても取りこぼさないよう，そのときの配列から外す
      setTasks((current) => current && current.filter((t) => t.id !== task.id))
      snackbar.show(`「${task.title}」を削除しました`)
    } catch (e) {
      snackbar.show((e as Error).message)
    }
  }

  return (
    <div className="task-list-page">
      <header className="task-list-nav">
        <Button onClick={onBack}>← 戻る</Button>
        <h1>タスク一覧</h1>
        {/* 取得が済んでから出す．取れていない一覧には足せない */}
        {tasks !== null && (
          <Button variant="primary" onClick={() => setAdding(true)}>
            ＋ 追加
          </Button>
        )}
      </header>

      {error && <p className="error">{error}</p>}
      {!error && tasks === null && <p className="task-list-note">読み込み中…</p>}
      {tasks !== null && tasks.length === 0 && (
        <p className="task-list-note">
          未完了のタスクはありません．「＋ 追加」から足せます．
        </p>
      )}
      {tasks !== null && tasks.length > 0 && (
        <div className="task-list">
          <div className="task-list-head">
            <span>タスク</span>
            <span>締め切り</span>
            <span className="task-list-head-minutes">見積もり</span>
          </div>
          <ul>
            {sortIncompleteTasks(tasks).map((task) => (
              <TaskRow
                key={task.id}
                task={task}
                today={today}
                onSelect={setEditing}
              />
            ))}
          </ul>
        </div>
      )}

      {adding && (
        <Modal title="タスクを追加" onClose={() => setAdding(false)}>
          <TaskForm
            initial={EMPTY_TASK_FORM_VALUES}
            save={createTask}
            submitLabel="追加"
            onSaved={handleCreated}
            onCancel={() => setAdding(false)}
          />
        </Modal>
      )}

      {editing && (
        <Modal title="タスクを編集" onClose={() => setEditing(null)}>
          <TaskForm
            initial={toTaskFormValues(editing)}
            save={(req) => updateTask(editing.id, req)}
            submitLabel="保存"
            onDelete={() => handleDelete(editing)}
            onSaved={handleUpdated}
            onCancel={() => setEditing(null)}
          />
        </Modal>
      )}
    </div>
  )
}

export default TaskListPage
