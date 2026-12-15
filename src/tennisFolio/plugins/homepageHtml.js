import { createElement } from 'react';
import { renderToStaticMarkup } from 'react-dom/server';
import CompetitionIntro from '../src/components/competition/home/CompetitionIntro.jsx';
import CompetitionGuide from '../src/components/competition/home/CompetitionGuide.jsx';
import {
  HOMEPAGE_DESCRIPTION,
  HOMEPAGE_TITLE,
} from '../src/components/competition/home/homepageSeo.js';

export default function homepageHtml() {
  return {
    name: 'tennisfolio-homepage-html',
    transformIndexHtml: {
      order: 'pre',
      handler(html, context) {
        // The production index is also the SPA fallback. Never put a root
        // canonical in that shared HTML; the homepage owns it at runtime.
        const pathname = context.originalUrl?.split('?')[0] ?? '/';
        const isHomepage = pathname === '/' || pathname === '/index.html';
        const content = isHomepage
          ? renderToStaticMarkup(createElement('main', { className: 'competition-page' },
            createElement(CompetitionIntro),
            createElement('section', { className: 'competition-loading', role: 'status' },
              createElement('p', null, '대진표 생성 도구를 불러오고 있어요.'),
              createElement('p', null, '생성과 경기 운영에는 JavaScript가 필요해요. 화면이 바뀌지 않으면 JavaScript 설정을 확인한 뒤 새로고침해 주세요.')
            ),
            createElement(CompetitionGuide)
          ))
          : '';

        return html
          .replaceAll('__HOMEPAGE_TITLE__', HOMEPAGE_TITLE)
          .replaceAll('__HOMEPAGE_DESCRIPTION__', HOMEPAGE_DESCRIPTION)
          .replace('<!--app-html-->', content);
      },
    },
  };
}
