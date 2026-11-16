import i18n from 'i18next';
import { initReactI18next } from 'react-i18next';
import LanguageDetector from 'i18next-browser-languagedetector';

import viCommon from './locales/vi/common.json';
import viAuth from './locales/vi/auth.json';
import viWorkspace from './locales/vi/workspace.json';
import viTask from './locales/vi/task.json';
import viLanding from './locales/vi/landing.json';
import viProfile from './locales/vi/profile.json';
import viProject from './locales/vi/project.json';
import viSprint from './locales/vi/sprint.json';
import viChat from './locales/vi/chat.json';
import viMeeting from './locales/vi/meeting.json';
import viAdmin from './locales/vi/admin.json';
import viActivitylog from './locales/vi/activitylog.json';
import viNotification from './locales/vi/notification.json';

import enCommon from './locales/en/common.json';
import enAuth from './locales/en/auth.json';
import enWorkspace from './locales/en/workspace.json';
import enTask from './locales/en/task.json';
import enLanding from './locales/en/landing.json';
import enProfile from './locales/en/profile.json';
import enProject from './locales/en/project.json';
import enSprint from './locales/en/sprint.json';
import enChat from './locales/en/chat.json';
import enMeeting from './locales/en/meeting.json';
import enAdmin from './locales/en/admin.json';
import enActivitylog from './locales/en/activitylog.json';
import enNotification from './locales/en/notification.json';

export const defaultNS = 'common';
export const resources = {
  vi: {
    common: viCommon,
    auth: viAuth,
    workspace: viWorkspace,
    task: viTask,
    landing: viLanding,
    profile: viProfile,
    project: viProject,
    sprint: viSprint,
    chat: viChat,
    meeting: viMeeting,
    admin: viAdmin,
    activitylog: viActivitylog,
    notification: viNotification,
  },
  en: {
    common: enCommon,
    auth: enAuth,
    workspace: enWorkspace,
    task: enTask,
    landing: enLanding,
    profile: enProfile,
    project: enProject,
    sprint: enSprint,
    chat: enChat,
    meeting: enMeeting,
    admin: enAdmin,
    activitylog: enActivitylog,
    notification: enNotification,
  },
} as const;

i18n
  .use(LanguageDetector)
  .use(initReactI18next)
  .init({
    resources,
    fallbackLng: 'vi',
    ns: ['common', 'auth', 'workspace', 'task', 'landing', 'profile', 'project', 'sprint', 'chat', 'meeting', 'admin', 'activitylog', 'notification'],
    defaultNS: 'common',
    interpolation: { escapeValue: false },
    detection: {
      order: ['localStorage', 'navigator'],
      caches: ['localStorage'],
      lookupLocalStorage: 'tntask_language',
    },
  });

export default i18n;
