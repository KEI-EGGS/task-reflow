import { useEffect, useState } from 'react'
import {
  completeTask,
  createTask,
  deleteTask,
  fetchCompletedTasks,
  fetchIncompleteTasks,
  uncompleteTask,
  updateTask,
  type CompletedTask,
  type CompletedTasksPage,
  type Task,
} from '../../api/tasks'
import { useSnackbar } from '../../contexts/SnackbarProvider'
import {
  groupCompletedByMonth,
  sortIncompleteTasks,
} from '../../functions/taskList'
import Button from '../Common/Button'
import Modal from '../Common/Modal'
import Tabs from '../Common/Tabs'
import CompletedMonth from './CompletedMonth'
import TaskForm from './TaskForm'
import { EMPTY_TASK_FORM_VALUES, toTaskFormValues } from './taskFormValues'
import TaskRow from './TaskRow'
import './TaskListPage.css'

/** 一覧のタブ．未完了と完了済みのどちらを出すかを選ぶ */
type ListTab = 'incomplete' | 'completed'

/** 取った1回分から，次に続きを取るときに送る日時を決める．続きが無ければ null */
function nextCursor(page: CompletedTasksPage): string | null {
  // 1回分は新しい順に並んで届くので，最後の1件がいちばん古い
  return page.hasMore ? page.tasks[page.tasks.length - 1].completedAt : null
}

type Props = {
  /** 今日の日付．yyyy-MM-dd */
  today: string
  onBack: () => void
}

/**
 * タスクの一覧の画面．「未完了」のタブには締め切りの早い順に，
 * 「完了済み」のタブには完了にした月ごとに新しい順で出す
 */
function TaskListPage({ today, onBack }: Props) {
  // 未完了のタスク．null は，まだ取れていないことを表す．0件（空の配列）と区別する
  const [incompleteTasks, setIncompleteTasks] = useState<Task[] | null>(null)
  const [incompleteError, setIncompleteError] = useState<string | null>(null)
  // 出しているタブ
  const [tab, setTab] = useState<ListTab>('incomplete')
  // 完了済みのタスク．null は，まだ取っていないことを表す．「完了済み」のタブを初めて開いたときに取る
  const [completedTasks, setCompletedTasks] = useState<CompletedTask[] | null>(
    null,
  )
  const [completedError, setCompletedError] = useState<string | null>(null)
  // 完了済みの続きを取るときに送る日時．これより前に完了にしたものを取る．null は，続きが無いことを表す．
  // サーバーが返した文字列をそのまま持つ．Date に直すと秒の下の桁が切られ，境目の1件を取りこぼす
  const [completedCursor, setCompletedCursor] = useState<string | null>(null)
  // 続きを取っている間は true．ボタンを押せなくして，同じ続きを2回足さないようにする
  const [loadingMore, setLoadingMore] = useState(false)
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
        if (current) setIncompleteTasks(fetched)
      })
      .catch((e: Error) => {
        if (current) setIncompleteError(e.message)
      })
    return () => {
      current = false
    }
  }, [])

  /** 完了済みの最初の分を取る．失敗したときは null のままにして，次にタブを開いたときに取り直せるようにする */
  async function loadCompleted() {
    setCompletedError(null)
    try {
      const page = await fetchCompletedTasks()
      setCompletedTasks(page.tasks)
      setCompletedCursor(nextCursor(page))
    } catch (e) {
      setCompletedError((e as Error).message)
    }
  }

  /** 完了済みの続きを取って，配列に足す．失敗したときは配列を変えず，通知で知らせる */
  async function loadMoreCompleted() {
    // 続きが無いときはボタンが出ないので，null のまま呼ばれることはない．型から null を外すための確認
    if (completedCursor === null) return
    setLoadingMore(true)
    try {
      const page = await fetchCompletedTasks(completedCursor)
      setCompletedTasks((current) => current && [...current, ...page.tasks])
      setCompletedCursor(nextCursor(page))
    } catch (e) {
      snackbar.show((e as Error).message)
    } finally {
      setLoadingMore(false)
    }
  }

  /** タブを切り替える．完了済みをまだ取っていなければ，ここで取る */
  function selectTab(next: ListTab) {
    setTab(next)
    if (next === 'completed' && completedTasks === null) loadCompleted()
  }

  /**
   * 追加に成功したときの反映．配列に足してモーダルを閉じ，通知で知らせる．
   * 足す位置は決めない．締め切りの順に並べるのは，描くときに sortIncompleteTasks が行う
   */
  function handleCreated(created: Task) {
    // 取得が済むまでは追加のボタンが出ないので，null のまま呼ばれることはない．型から null を外すための確認
    if (!incompleteTasks) return
    setIncompleteTasks([...incompleteTasks, created])
    setAdding(false)
    snackbar.show(`「${created.title}」を追加しました`)
  }

  /**
   * 更新に成功したときの反映．同じ id のタスクを差し替えてモーダルを閉じ，通知で知らせる．
   * 更新では完了かどうかは変わらないので，返ってきたタスクを見れば，どちらの一覧のものかが分かる．
   * 締め切りが変わったときの並べ直しは，描くときに sortIncompleteTasks が行う
   */
  function handleUpdated(updated: Task) {
    const { completedAt } = updated
    if (completedAt === null) {
      setIncompleteTasks(
        (current) =>
          current && current.map((t) => (t.id === updated.id ? updated : t)),
      )
    } else {
      // 完了の日時が null でないと確かめた値を入れ直して，完了済みのタスクの型にする
      const completed: CompletedTask = { ...updated, completedAt }
      setCompletedTasks(
        (current) =>
          current &&
          current.map((t) => (t.id === completed.id ? completed : t)),
      )
    }
    setEditing(null)
    snackbar.show(`「${updated.title}」を更新しました`)
  }

  /**
   * 未完了の行のチェックが押されたとき．完了にして一覧から外し，通知のボタンから元に戻せるようにする．
   * 失敗したときは一覧を変えず，通知で知らせる
   */
  async function handleComplete(task: Task) {
    try {
      const completed = await completeTask(task.id)
      setIncompleteTasks(
        (current) => current && current.filter((t) => t.id !== completed.id),
      )
      // 完了済みを取得済みなら，そこにも足す．まだ取っていなければ，タブを開いたときの取得に入ってくる．
      // 足す位置は決めない．新しい順に並べるのは，描くときに groupCompletedByMonth が行う．
      // 同じ id を先に除くのは，完了済みの取得と行き違いになったときに，同じタスクが2つ入らないようにするため
      setCompletedTasks(
        (current) =>
          current && [
            completed,
            ...current.filter((t) => t.id !== completed.id),
          ],
      )
      snackbar.show(`「${completed.title}」を完了にしました`, {
        label: '元に戻す',
        onClick: () => handleUncomplete(completed),
      })
    } catch (e) {
      snackbar.show((e as Error).message)
    }
  }

  /**
   * 完了を取り消す．完了済みの一覧から外して未完了の一覧に足し，通知で知らせる．
   * 通知の「元に戻す」と，完了済みの行のチェックの両方から呼ぶ．
   * 失敗したときは一覧を変えず，通知で知らせる
   */
  async function handleUncomplete(task: Task) {
    try {
      const restored = await uncompleteTask(task.id)
      setCompletedTasks(
        (current) => current && current.filter((t) => t.id !== restored.id),
      )
      setIncompleteTasks((current) => current && [...current, restored])
      snackbar.show(`「${restored.title}」を未完了に戻しました`)
    } catch (e) {
      snackbar.show((e as Error).message)
    }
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
      // 通信を待つ間に一覧が変わっていても取りこぼさないよう，そのときの配列から外す．
      // 未完了と完了済みのどちらにあっても外れるよう，両方から外す
      setIncompleteTasks(
        (current) => current && current.filter((t) => t.id !== task.id),
      )
      setCompletedTasks(
        (current) => current && current.filter((t) => t.id !== task.id),
      )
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
        {incompleteTasks !== null && (
          <Button variant="primary" onClick={() => setAdding(true)}>
            ＋ 追加
          </Button>
        )}
      </header>

      <Tabs
        tabs={[
          { key: 'incomplete', label: '未完了' },
          { key: 'completed', label: '完了済み' },
        ]}
        selected={tab}
        onSelect={selectTab}
      />

      {tab === 'incomplete' && (
        <>
          {incompleteError && <p className="error">{incompleteError}</p>}
          {!incompleteError && incompleteTasks === null && (
            <p className="task-list-note">読み込み中…</p>
          )}
          {incompleteTasks !== null && incompleteTasks.length === 0 && (
            <p className="task-list-note">
              未完了のタスクはありません．「＋ 追加」から足せます．
            </p>
          )}
          {incompleteTasks !== null && incompleteTasks.length > 0 && (
            <div className="task-list">
              <div className="task-list-head">
                <span>タスク</span>
                <span>締め切り</span>
                <span className="task-list-head-minutes">見積もり</span>
              </div>
              <ul>
                {sortIncompleteTasks(incompleteTasks).map((task) => (
                  <TaskRow
                    key={task.id}
                    task={task}
                    today={today}
                    onSelect={setEditing}
                    onToggle={handleComplete}
                  />
                ))}
              </ul>
            </div>
          )}
        </>
      )}

      {tab === 'completed' && (
        <>
          {completedError && <p className="error">{completedError}</p>}
          {!completedError && completedTasks === null && (
            <p className="task-list-note">読み込み中…</p>
          )}
          {completedTasks !== null && completedTasks.length === 0 && (
            <p className="task-list-note">完了済みのタスクはありません．</p>
          )}
          {completedTasks !== null && completedTasks.length > 0 && (
            <div className="task-list">
              <div className="task-list-head">
                <span>タスク</span>
                <span>完了した日</span>
                <span className="task-list-head-minutes">見積もり</span>
              </div>
              {groupCompletedByMonth(completedTasks).map((group) => (
                <CompletedMonth
                  key={group.month}
                  group={group}
                  today={today}
                  onSelect={setEditing}
                  onToggle={handleUncomplete}
                />
              ))}
              {completedCursor !== null && (
                <div className="task-list-more">
                  <Button onClick={loadMoreCompleted} disabled={loadingMore}>
                    {loadingMore ? '読み込み中…' : 'さらに前を読み込む'}
                  </Button>
                </div>
              )}
            </div>
          )}
        </>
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
