# Competition Design System

대진표 생성/상세 화면에서 사용하는 색상 규칙이다. Competition UI를 수정할 때는 새 색을 바로 추가하지 말고 `src/tennisFolio/src/styles/competition-theme.css`의 CSS 변수를 먼저 사용한다.

## Core Colors

| Role | Variable | Value | Use |
| --- | --- | --- | --- |
| Page background | `--competition-page-bg` | `#f5f7fa` | 대진표 화면 바깥 배경 |
| Surface | `--competition-surface` | `#ffffff` | 카드, 패널, 입력 표면 |
| Soft surface | `--competition-surface-soft` | `#f8fafc` | 칩, hover, 가벼운 내부 영역 |
| Accent surface | `--competition-surface-accent` | `#eef8ff` | “대기 경기 운영” 같은 안내성 강조 |
| Primary | `--competition-primary` | `#0f172a` | 확인, 저장, 생성, 선택 상태, 주요 제목 |
| Body text | `--competition-text-body` | `#475569` | 설명 문장, 보조 본문 |
| Muted text | `--competition-text-muted` | `#64748b` | 라벨, 보조 메타 정보 |
| Border | `--competition-border` | `#e3e8ef` | 카드/패널 기본 선 |
| Strong border | `--competition-border-strong` | `#cbd5e1` | 취소 버튼, 비활성 컨트롤 선 |

## Button Rules

- 확인, 저장, 생성, 적용: `--competition-primary` 배경에 흰 텍스트를 사용한다.
- Hover가 필요한 primary 버튼: `--competition-primary-hover`를 사용한다.
- 취소, 닫기, 뒤로: `--competition-surface` 배경, `--competition-border-strong` 선, `--competition-text-body` 텍스트를 사용한다.
- 삭제, 초기화, 되돌릴 수 없는 변경: `--competition-danger-bg`, `--competition-danger-border`, `--competition-danger`를 사용한다.
- 비활성 버튼: `--competition-primary-disabled` 배경과 `--competition-text-muted` 텍스트를 사용한다.

## Status Rules

- 성공/가능: `--competition-ok`, `--competition-ok-bg`, `--competition-ok-border`.
- 오류/불가/위험: `--competition-danger`, `--competition-danger-bg`, `--competition-danger-border`.
- 주의/경고: `--competition-warning`, `--competition-warning-bg`, `--competition-warning-border`.
- 상태색은 메시지, 배지, 작은 안내에만 사용한다. 큰 CTA 버튼이나 페이지 배경에는 사용하지 않는다.

## Gender Badge Rules

- 남성 배지: `--competition-male`, `--competition-male-bg`.
- 여성 배지: `--competition-female`, `--competition-female-bg`.
- 성별 색은 배지, 짧은 라벨, 참가자 구분에만 사용한다. 큰 카드 배경이나 주요 버튼에는 사용하지 않는다.

## Change Rule

새 색상이 필요하면 다음 순서로 처리한다.

1. 기존 변수로 표현 가능한지 먼저 확인한다.
2. 불가능하면 이 문서에 역할과 사용 범위를 추가한다.
3. `competition-theme.css`에 변수로 추가한다.
4. 실제 CSS에서는 hex 값을 직접 쓰지 않고 변수를 사용한다.
