import type { Task } from '../../api/tasks'
import {
  formatDay,
  formatDeadline,
  isOverdue,
  toLocalDay,
} from '../../functions/taskList'
import './TaskRow.css'

type Props = {
  task: Task
  /** 今日の日付．yyyy-MM-dd．締め切りを過ぎたかどうかと，年を出すかどうかを決めるのに使う */
  today: string
  /** 行が押されたとき．押されたタスクを渡す */
  onSelect: (task: Task) => void
  /** チェックが押されたとき．押されたタスクを渡す．完了にするか戻すかは，親がタスクの状態を見て決める */
  onToggle: (task: Task) => void
}

/**
 * タスクの一覧の1行．左に完了のチェック，その右にタスク名・日付・見積もりを並べて出す．
 * 日付は，未完了なら締め切り，完了済みなら完了にした日．
 * チェックを押すと onToggle を，それ以外の所を押すと onSelect を呼ぶ
 */
function TaskRow({ task, today, onSelect, onToggle }: Props) {
  const completed = task.completedAt !== null
  const overdue = isOverdue(task, today)

  return (
    <li className={completed ? 'task-row completed' : 'task-row'}>
      {/* label で包んで，チェックのまわりの余白も押せるようにする */}
      <label className="task-row-check">
        <input
          type="checkbox"
          checked={completed}
          onChange={() => onToggle(task)}
          aria-label={
            completed
              ? `「${task.title}」を未完了に戻す`
              : `「${task.title}」を完了にする`
          }
        />
      </label>
      {/* button にしておくと，Tab で移れて Enter でも押せる */}
      <button
        type="button"
        className="task-row-body"
        onClick={() => onSelect(task)}
      >
        <span className="task-row-title">{task.title}</span>
        <span
          className={
            !completed && task.deadline === null
              ? 'task-row-deadline none'
              : 'task-row-deadline'
          }
        >
          {task.completedAt !== null
            ? formatDay(toLocalDay(task.completedAt), today)
            : formatDeadline(task.deadline, today)}
          {/* 色だけに頼らず，文字でも過ぎていることを示す */}
          {overdue && <span className="task-row-overdue">超過</span>}
        </span>
        <span className="task-row-minutes">{task.minutes}分</span>
      </button>
    </li>
  )
}

export default TaskRow
