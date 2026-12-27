import { useState } from 'react'
import {
  deleteFixedEvent,
  updateFixedEvent,
  type FixedEvent,
} from '../../api/fixedEvents'
import Button from '../Common/Button'
import EventForm from './EventForm'
import './EventDetail.css'

type Props = {
  event: FixedEvent
  /** 更新に成功したとき．書き換えた後の予定を渡す */
  onUpdated: (event: FixedEvent) => void
  /** 削除に成功したとき．消した予定を渡す */
  onDeleted: (event: FixedEvent) => void
}

/**
 * 固定イベント1件の内容と，編集・削除のボタン．モーダルの中身として使う．
 * 「編集」を押すと，内容の表示が入力フォームに替わる．
 * タイトルはモーダルの見出しに出すので，ここには出さない
 */
function EventDetail({ event, onUpdated, onDeleted }: Props) {
  // true の間は，内容の表示の代わりに編集のフォームを出す．
  // モーダルを閉じるとこの部品ごと取り除かれるので，次に開いたときは表示から始まる
  const [editing, setEditing] = useState(false)
  // 削除の通信中は true．ボタンを押せなくして，二重に送らないようにする
  const [deleting, setDeleting] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const isRecurring = event.recurringEventId !== null

  async function handleDelete() {
    if (!window.confirm(`「${event.title}」を削除しますか？`)) return
    setDeleting(true)
    setError(null)
    try {
      await deleteFixedEvent(event.id)
      onDeleted(event)
    } catch (e) {
      // 失敗したら閉じずに，この中にエラーを出す．もう一度押せるようにボタンを戻す
      setError((e as Error).message)
      setDeleting(false)
    }
  }

  if (editing) {
    return (
      <EventForm
        initial={{
          date: event.date,
          startTime: event.startTime,
          endTime: event.endTime,
          title: event.title,
          // フォームは未入力を空文字で持つ
          description: event.description ?? '',
        }}
        save={(req) => updateFixedEvent(event.id, req)}
        submitLabel="保存"
        note={
          isRecurring
            ? 'この日の予定だけが変わり，毎週の予定からは外れます．毎週の予定を変えるときは，設定の「繰り返し予定」から変えてください．'
            : undefined
        }
        onSaved={onUpdated}
        onCancel={() => setEditing(false)}
      />
    )
  }

  return (
    <div className="event-detail">
      {error && <p className="error">{error}</p>}
      <dl>
        <dt>日付</dt>
        <dd>{event.date}</dd>
        <dt>時間</dt>
        <dd>
          {event.startTime}〜{event.endTime}
        </dd>
        {event.description && (
          <>
            <dt>説明</dt>
            <dd>{event.description}</dd>
          </>
        )}
      </dl>
      {isRecurring && (
        <p className="event-detail-note">
          毎週の予定です．削除しても，ほかの週の予定は残ります．
        </p>
      )}
      <div className="event-detail-actions">
        <Button
          variant="danger"
          className="event-detail-delete"
          onClick={handleDelete}
          disabled={deleting}
        >
          {isRecurring ? 'この日だけ削除' : '削除'}
        </Button>
        <Button onClick={() => setEditing(true)} disabled={deleting}>
          編集
        </Button>
      </div>
    </div>
  )
}

export default EventDetail
