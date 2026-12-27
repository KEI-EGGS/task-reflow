import './RepeatIcon.css'

/**
 * 繰り返しの印．輪になった矢印．
 * 文字の「↻」は画面のフォントに入っておらず，その字だけ別のフォントで出て大きさが揃わないので，図形で描く．
 * 大きさは周りの文字に，色は周りの文字の色に合わせる
 */
function RepeatIcon() {
  return (
    <svg
      className="repeat-icon"
      viewBox="0 0 16 16"
      width="1em"
      height="1em"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.6"
      strokeLinecap="round"
      strokeLinejoin="round"
      // 色や形だけでは読み上げに伝わらないので，名前を付ける
      role="img"
      aria-label="繰り返し"
    >
      {/* 右側に切れ目のある輪．先を矢じりの角まで伸ばす．
          切れ目が狭いと，小さく出たときに閉じた輪に見える */}
      <path d="M11.7 12.7A6 6 0 1 1 12.1 3.8l3.2 2.9" />
      {/* 切れ目の先の矢じり */}
      <path d="M15.3 2.7v4h-4" />
    </svg>
  )
}

export default RepeatIcon
