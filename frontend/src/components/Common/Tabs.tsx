import './Tabs.css'

type Tab<K extends string> = {
  /** タブを見分ける値 */
  key: K
  /** タブに出す文字 */
  label: string
}

type Props<K extends string> = {
  tabs: Tab<K>[]
  /** 選ばれているタブの key */
  selected: K
  /** タブが押されたとき．押されたタブの key を渡す */
  onSelect: (key: K) => void
}

/**
 * 横に並んだタブ．どれが選ばれているかは親が持ち，ここは見た目と，押されたことの通知だけを受け持つ．
 * タブに応じて何を出すかも，親が決める
 */
function Tabs<K extends string>({ tabs, selected, onSelect }: Props<K>) {
  return (
    <div className="tabs" role="tablist">
      {tabs.map((tab) => (
        <button
          key={tab.key}
          // フォームの中に置かれても，押したときに送信にならないようにする
          type="button"
          role="tab"
          aria-selected={tab.key === selected}
          className={tab.key === selected ? 'tabs-tab selected' : 'tabs-tab'}
          onClick={() => onSelect(tab.key)}
        >
          {tab.label}
        </button>
      ))}
    </div>
  )
}

export default Tabs
