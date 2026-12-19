import { useState } from 'react'
import { deleteFixedEvent, type FixedEvent } from '../../api/fixedEvents'
import './EventDetail.css'

type Props = {
  event: FixedEvent
  /** 削除に成功したとき．消した予定を渡す */
  onDeleted: (event: FixedEvent) => void
}

/**
 * 固定イベント1件の内容と，削除ボタン．モーダルの中身として使う．
 * タイトルはモーダルの見出しに出すので，ここには出さない
 */
function EventDetail({ event, onDeleted }: Props) {
  // 削除の通信中は true．ボタンを押せなくして，二重に送らないようにする
  const [deleting, setDeleting] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const isRecurring = event.recurringEventId !== null

  async function handleDelete() {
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
        <button onClick={handleDelete} disabled={deleting}>
          {isRecurring ? 'この日だけ削除' : '削除'}
        </button>
      </div>
    </div>
  )
}

export default EventDetail
