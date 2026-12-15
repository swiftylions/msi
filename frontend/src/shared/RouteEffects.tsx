import { Component, type ReactNode, useEffect } from 'react'
import { useLocation, useNavigationType } from 'react-router'

/** A new page opens at the top; going back leaves the browser to restore the place. */
export function ScrollToTop() {
  const { key } = useLocation()
  const type = useNavigationType()
  useEffect(() => {
    if (type !== 'POP') window.scrollTo(0, 0)
  }, [key, type])
  return null
}

/** A page whose code could not be fetched (offline, or a new release) shows this instead of a blank screen. */
export class PageErrors extends Component<{ children: ReactNode }, { failed: boolean }> {
  state = { failed: false }

  static getDerivedStateFromError() {
    return { failed: true }
  }

  render() {
    return this.state.failed
      ? <p role="alert">صفحه باز نشد. <a className="underline" href="">دوباره امتحان کنید</a></p>
      : this.props.children
  }
}
