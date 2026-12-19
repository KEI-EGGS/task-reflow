import type { Task } from '../../api/tasks'
import './TaskList.css'

type Props = {
  /** この日のタスク．position 順で渡される */
  tasks: Task[]
  onToggleDone: (task: Task) => void
  onRemove: (task: Task) => void
}

/** 1日ぶんのタスクを，カードにして縦に並べる */
function TaskList({ tasks, onToggleDone, onRemove }: Props) {
  return (
    // タスクの上のクリックは，列の空き領域のクリック（追加）として扱わない
    <ul className="tasks" onClick={(e) => e.stopPropagation()}>
      {tasks.map((task) => (
        <li key={task.id} className={task.status === 'done' ? 'done' : ''}>
          <input
            type="checkbox"
            checked={task.status === 'done'}
            onChange={() => onToggleDone(task)}
          />
          <span className="title">{task.title}</span>
          <span className="minutes">{task.minutes}分</span>
          <button className="remove" onClick={() => onRemove(task)}>
            ×
          </button>
        </li>
      ))}
    </ul>
  )
}

export default TaskList
