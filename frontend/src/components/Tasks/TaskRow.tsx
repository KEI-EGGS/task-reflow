import type { Task } from '../../api/tasks'
import { formatDeadline, isOverdue } from '../../functions/taskList'
import './TaskRow.css'

type Props = {
  task: Task
  /** 今日の日付．yyyy-MM-dd．締め切りを過ぎたかどうかと，年を出すかどうかを決めるのに使う */
  today: string
  /** 行が押されたとき．押されたタスクを渡す */
  onSelect: (task: Task) => void
}

/** タスクの一覧の1行．タスク名・締め切り・見積もりを横に並べて出す．押すと onSelect を呼ぶ */
function TaskRow({ task, today, onSelect }: Props) {
  const overdue = isOverdue(task, today)

  return (
    <li className="task-row">
      {/* button にしておくと，Tab で移れて Enter でも押せる */}
      <button
        type="button"
        className="task-row-body"
        onClick={() => onSelect(task)}
      >
        <span className="task-row-title">{task.title}</span>
        <span
          className={
            task.deadline === null
              ? 'task-row-deadline none'
              : 'task-row-deadline'
          }
        >
          {formatDeadline(task.deadline, today)}
          {/* 色だけに頼らず，文字でも過ぎていることを示す */}
          {overdue && <span className="task-row-overdue">超過</span>}
        </span>
        <span className="task-row-minutes">{task.minutes}分</span>
      </button>
    </li>
  )
}

export default TaskRow
