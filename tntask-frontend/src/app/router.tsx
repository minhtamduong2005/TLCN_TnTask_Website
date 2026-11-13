import { createBrowserRouter, Navigate } from 'react-router-dom';
import { SignInPage } from '@/features/auth/components/SignInPage';
import { RegisterPage } from '@/features/auth/components/RegisterPage';
import { ForgotPasswordPage } from '@/features/auth/components/ForgotPasswordPage';
import { ResetPasswordPage } from '@/features/auth/components/ResetPasswordPage';
import { ProfilePage } from '@/features/auth/components/ProfilePage';
import { HomePage } from '@/features/workspace/components/HomePage';
import { WorkspaceSettingsPage } from '@/features/workspace/components/WorkspaceSettingsPage';
import { AcceptInvitationPage } from '@/features/workspace/components/AcceptInvitationPage';
import { LandingPage } from '@/features/landing/components/LandingPage';
import {
  AdminGuard,
  AdminLayout,
  AdminOverviewPage,
  AdminUsersPage,
  AdminWorkspacesPage,
  AdminAuditLogPage,
} from '@/features/admin';

export const router = createBrowserRouter([
  {
    path: '/',
    element: <LandingPage />,
  },
  {
    path: '/workspace',
    element: <HomePage />,
  },
  {
    path: '/workspace/settings',
    element: <WorkspaceSettingsPage />,
  },
  {
    path: '/workspace/invitations/:token/accept',
    element: <AcceptInvitationPage />,
  },
  {
    path: '/profile',
    element: <ProfilePage />,
  },
  {
    path: '/admin',
    element: <AdminGuard />,
    children: [
      {
        element: <AdminLayout />,
        children: [
          {
            index: true,
            element: <AdminOverviewPage />,
          },
          {
            path: 'users',
            element: <AdminUsersPage />,
          },
          {
            path: 'workspaces',
            element: <AdminWorkspacesPage />,
          },
          {
            path: 'audit-logs',
            element: <AdminAuditLogPage />,
          },
        ],
      },
    ],
  },
  {
    path: '/login',
    element: <SignInPage />,
  },
  {
    path: '/register',
    element: <RegisterPage />,
  },
  {
    path: '/forgot-password',
    element: <ForgotPasswordPage />,
  },
  {
    path: '/reset-password',
    element: <ResetPasswordPage />,
  },
  {
    path: '*',
    element: <Navigate to="/" replace />,
  },
]);
