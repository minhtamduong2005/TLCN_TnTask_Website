import React, { useState } from 'react';
import { RouterProvider } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { router } from './router';
import { LanguageOnboardingModal } from '@/shared/components/LanguageOnboardingModal';
import { WorkspaceProvider } from '@/features/workspace/context/WorkspaceContext';

export const App: React.FC = () => {
  const [queryClient] = useState(
    () =>
      new QueryClient({
        defaultOptions: {
          queries: {
            refetchOnWindowFocus: false,
            retry: 1,
          },
        },
      })
  );

  return (
    <QueryClientProvider client={queryClient}>
      <WorkspaceProvider>
        <RouterProvider router={router} />
        <LanguageOnboardingModal />
      </WorkspaceProvider>
    </QueryClientProvider>
  );
};

export default App;
