import React from 'react';

// Browser APIs and router hooks must stay out of this statically rendered content.
export default function CompetitionIntro() {
  return (
    <header className="competition-hero">
      <div className="competition-hero-content">
        <h1>테니스 대진표 만들기</h1>
        <p>
          테니스 복식 대진표를 자동으로 편성하고 코트별 경기를 운영하세요.
          참가 인원과 코트 수를 정하면 시작할 수 있어요.
        </p>
        <div className="competition-hero-points" aria-label="대진표 생성 특징">
          <span>복식 전용</span>
          <span>코트별 운영</span>
          <span>링크 공유</span>
        </div>
        <p><a href="/clubs">클럽에서 참가자를 선택해 대진표 운영하기</a></p>
      </div>
    </header>
  );
}
