import { useEffect, useState } from 'react'
import { fetchIncompleteTasks, type Task } from '../../api/tasks'
import { sortIncompleteTasks } from '../../functions/taskList'
import Button from '../Common/Button'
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

  return (
    <div className="task-list-page">
      <header className="task-list-nav">
        <Button onClick={onBack}>← 戻る</Button>
        <h1>タスク一覧</h1>
      </header>

      {error && <p className="error">{error}</p>}
      {!error && tasks === null && <p className="task-list-note">読み込み中…</p>}
      {tasks !== null && tasks.length === 0 && (
        <p className="task-list-note">
          未完了のタスクはありません．週の画面の「＋ 追加」から足せます．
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
              <TaskRow key={task.id} task={task} today={today} />
            ))}
          </ul>
        </div>
      )}
    </div>
  )
}

export default TaskListPage
