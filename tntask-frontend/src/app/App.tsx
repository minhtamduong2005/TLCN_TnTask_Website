import React from 'react';
import { RouterProvider } from 'react-router-dom';
import { router } from './router';
import { LanguageOnboardingModal } from '@/shared/components/LanguageOnboardingModal';
import { WorkspaceProvider } from '@/features/workspace/context/WorkspaceContext';

export const App: React.FC = () => {
  return (
    <WorkspaceProvider>
      <RouterProvider router={router} />
      <LanguageOnboardingModal />
    </WorkspaceProvider>
  );
};

export default App;
