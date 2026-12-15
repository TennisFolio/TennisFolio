import { Helmet } from 'react-helmet-async';
import {
  HOMEPAGE_DESCRIPTION,
  HOMEPAGE_TITLE,
} from './competition/home/homepageSeo.js';

function MetatagRenderer({ canonical }) {
  return <Helmet>
    <title>{HOMEPAGE_TITLE}</title>
    <meta name="description" content={HOMEPAGE_DESCRIPTION} />
    <meta name="author" content="TennisFolio Team" />
    <meta property="og:title" content={HOMEPAGE_TITLE} />
    <meta property="og:description" content={HOMEPAGE_DESCRIPTION} />
    <meta property="og:image" content="https://tennisfolio.net/img/meta/tennisfolio-preview.png" />
    <meta property="og:url" content="https://tennisfolio.net/" />
    <meta name="twitter:card" content="summary_large_image" />
    {canonical && <link rel="canonical" href={canonical} />}
  </Helmet>;
}

export default MetatagRenderer;
