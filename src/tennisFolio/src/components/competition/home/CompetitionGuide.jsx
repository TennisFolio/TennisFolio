import React from 'react';

export default function CompetitionGuide() {
  return (
    <div className="competition-guide">
      <section aria-labelledby="draw-guide-title">
        <h2 id="draw-guide-title">테니스 대진표, 이렇게 만드세요</h2>
        <ol className="competition-guide-steps">
          <li>
            <h3>참가 인원과 코트 수 정하기</h3>
            <p>남녀 참가 인원과 사용할 코트 수를 입력하세요. 참가자 이름도 입력할 수 있어요.</p>
          </li>
          <li>
            <h3>경기 방식 선택하기</h3>
            <p>참가자가 정해졌다면 전체 대진을, 중간 합류와 퇴장이 있다면 진행형 대진을 선택하세요.</p>
          </li>
          <li>
            <h3>대진표를 공유하고 경기 운영하기</h3>
            <p>생성된 경기표를 링크로 공유하세요. 운영자는 경기 진행과 점수를 관리할 수 있어요.</p>
          </li>
        </ol>
      </section>

      <section aria-labelledby="draw-example-title">
        <h2 id="draw-example-title">8명, 2코트 복식 대진표 예시</h2>
        <p>복식 한 경기는 4명이 함께해요. 8명이 2개 코트를 사용하면 동시에 2경기를 진행할 수 있어요.</p>
        <div className="competition-guide-table-wrap">
          <table>
            <caption>첫 경기의 조합 예시 · 실제 생성 결과와는 다를 수 있어요</caption>
            <thead>
              <tr><th scope="col">코트</th><th scope="col">첫 번째 팀</th><th scope="col">상대 팀</th></tr>
            </thead>
            <tbody>
              <tr><th scope="row">1코트</th><td>참가자 1 · 2</td><td>참가자 3 · 4</td></tr>
              <tr><th scope="row">2코트</th><td>참가자 5 · 6</td><td>참가자 7 · 8</td></tr>
            </tbody>
          </table>
        </div>
      </section>

      <section aria-labelledby="draw-mode-title">
        <h2 id="draw-mode-title">전체 대진과 진행형 대진의 차이</h2>
        <h3>일정을 미리 정할 때는 전체 대진</h3>
        <p>입력한 총 경기 수만큼 대진을 한 번에 만들어요. 참가자가 확정된 정기전이나 연습 경기에 사용할 수 있어요.</p>
        <h3>현장에서 조정할 때는 진행형 대진</h3>
        <p>참가자를 추가하거나 대기 처리하면서 빈 코트에 다음 경기를 배정해요. 늦게 오는 사람이나 먼저 돌아가는 사람이 있을 때 사용할 수 있어요.</p>
      </section>

      <section aria-labelledby="draw-faq-title">
        <h2 id="draw-faq-title">대진표 만들기 전에 궁금한 점</h2>
        <details open>
          <summary>몇 명부터 테니스 대진표를 만들 수 있나요?</summary>
          <p>최소 4명이 필요해요. 동시에 사용할 코트마다 4명이 있어야 하므로 2코트는 최소 8명이 필요해요. 부족하면 코트 수를 줄여 주세요.</p>
        </details>
        <details>
          <summary>단식이나 탈락식 토너먼트도 만들 수 있나요?</summary>
          <p>현재 이 생성기는 복식 경기 편성을 위한 도구예요. 단식이나 승자가 다음 라운드로 올라가는 탈락식 토너먼트는 지원하지 않아요.</p>
        </details>
        <details>
          <summary>혼합복식을 제외할 수 있나요?</summary>
          <p>전체 대진에서 ‘혼복 제외’를 선택할 수 있어요. 남녀 참가 인원과 코트 수에 따라 가능한 조합이 달라지며, 편성할 수 없으면 입력 화면에서 안내해요.</p>
        </details>
        <details>
          <summary>참가자에게 대진표를 어떻게 전달하나요?</summary>
          <p>생성 후 대회 화면의 공유 링크를 전달하면 참가자가 대진표를 확인할 수 있어요. 편집은 운영 권한이 있는 화면에서 진행해 주세요.</p>
        </details>
      </section>
    </div>
  );
}
