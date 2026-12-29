import type { Task } from '../../api/tasks'
import { formatDeadline, isOverdue } from '../../functions/taskList'
import './TaskRow.css'

type Props = {
  task: Task
  /** 今日の日付．yyyy-MM-dd．締め切りを過ぎたかどうかと，年を出すかどうかを決めるのに使う */
  today: string
}

/** タスクの一覧の1行．タスク名・締め切り・見積もりを，横に並べて出す */
function TaskRow({ task, today }: Props) {
  const overdue = isOverdue(task, today)

  return (
    <li className="task-row">
      <div className="task-row-body">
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
      </div>
    </li>
  )
}

export default TaskRow
