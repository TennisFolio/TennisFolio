import { Link } from 'react-router-dom';
import './Competition.css';

export default function MeetingRetired() {
  return <main className="competition-page"><section className="competition-panel">
    <h1>모임 기능이 종료되었습니다</h1>
    <p>참석·대기·불참 응답은 더 이상 받지 않습니다. 클럽에서 참가자를 선택해 대진표를 운영해 주세요.</p>
    <p><Link to="/clubs">클럽 목록</Link> · <Link to="/">일반 대진표 만들기</Link></p>
    <p>기존 대진표 공유 링크에서는 경기와 결과를 계속 확인할 수 있습니다.</p>
  </section></main>;
}
