import type { Task } from '../../api/tasks'
import { formatMonth, type CompletedMonthGroup } from '../../functions/taskList'
import TaskRow from './TaskRow'
import './CompletedMonth.css'

type Props = {
  /** 1つの月と，その月に完了にしたタスク */
  group: CompletedMonthGroup
  /** 今日の日付．yyyy-MM-dd */
  today: string
  onSelect: (task: Task) => void
  onToggle: (task: Task) => void
}

/** 完了済みの一覧の，1か月分．月の見出しの下に，その月に完了にしたタスクの行を並べる */
function CompletedMonth({ group, today, onSelect, onToggle }: Props) {
  return (
    <section className="completed-month">
      <h2 className="completed-month-head">{formatMonth(group.month)}</h2>
      <ul>
        {group.tasks.map((task) => (
          <TaskRow
            key={task.id}
            task={task}
            today={today}
            onSelect={onSelect}
            onToggle={onToggle}
          />
        ))}
      </ul>
    </section>
  )
}

export default CompletedMonth
