import { motion } from 'framer-motion';
import { useEffect } from 'react';
import CompetitionCreateForm from '../components/competition/CompetitionCreateForm';
import CompetitionIntro from '../components/competition/home/CompetitionIntro';
import CompetitionGuide from '../components/competition/home/CompetitionGuide';
import { HOMEPAGE_URL } from '../components/competition/home/homepageSeo';
import MetatagRenderer from '../components/MetatagRenderer';
import './Competition.css';
import { trackEvent } from '../utils/analytics';

const itemTransition = { duration: 0.28, ease: [0.22, 1, 0.36, 1] };
const MotionSection = motion.section;

function Competition() {
  useEffect(() => {
    trackEvent('competition_create_funnel_step', {
      funnel_step: 'create_form_view',
      competition_type: 'general',
    });
  }, []);

  return (
    <main className="competition-page">
      <MetatagRenderer canonical={HOMEPAGE_URL} />
      <CompetitionIntro />

      <MotionSection
        className="competition-panel"
        initial={{ opacity: 0, y: 18 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ ...itemTransition, delay: 0.08 }}
      >
        <CompetitionCreateForm />
      </MotionSection>
      <CompetitionGuide />
    </main>
  );
}

export default Competition;
