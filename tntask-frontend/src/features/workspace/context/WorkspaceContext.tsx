import React, { createContext, useContext, useState, useEffect, useCallback, useMemo } from 'react';
import { workspaceApi } from '../api/workspaceApi';
import { CreateWorkspacePayload, WorkspaceDetail, WorkspaceRole, WorkspaceSummary } from '../types';
import { authApi } from '@/features/auth/api/authApi';
import { extractErrorText } from '@/shared/utils/uiMessage';

const ACTIVE_WORKSPACE_KEY = 'tntask_active_workspace_id';

interface WorkspaceContextType {
  workspaces: WorkspaceSummary[];
  activeWorkspace: WorkspaceSummary | null;
  activeWorkspaceId: string | null;
  setActiveWorkspaceId: (id: string) => void;
  isLoading: boolean;
  error: string | null;
  refreshWorkspaces: () => Promise<WorkspaceSummary[]>;
  createWorkspace: (payload: CreateWorkspacePayload) => Promise<WorkspaceDetail>;
  isOwner: boolean;
  isManager: boolean;
}

const WorkspaceContext = createContext<WorkspaceContextType | undefined>(undefined);

export const WorkspaceProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [workspaces, setWorkspaces] = useState<WorkspaceSummary[]>([]);
  const [activeWorkspaceId, setActiveWorkspaceIdState] = useState<string | null>(() => {
    return localStorage.getItem(ACTIVE_WORKSPACE_KEY);
  });
  const [isLoading, setIsLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const refreshWorkspaces = useCallback(async (): Promise<WorkspaceSummary[]> => {
    if (!authApi.isAuthenticated()) {
      setWorkspaces([]);
      setActiveWorkspaceIdState(null);
      return [];
    }
    setIsLoading(true);
    setError(null);
    try {
      const data = await workspaceApi.getUserWorkspaces();
      setWorkspaces(data);

      // If active workspace is not set or not in the returned list, auto pick first
      const savedId = localStorage.getItem(ACTIVE_WORKSPACE_KEY);
      const exists = data.some((ws) => ws.id === savedId);

      if (exists && savedId) {
        setActiveWorkspaceIdState(savedId);
      } else if (data.length > 0) {
        const firstId = data[0].id;
        setActiveWorkspaceIdState(firstId);
        localStorage.setItem(ACTIVE_WORKSPACE_KEY, firstId);
      } else {
        setActiveWorkspaceIdState(null);
        localStorage.removeItem(ACTIVE_WORKSPACE_KEY);
      }
      return data;
    } catch (err) {
      setError(extractErrorText(err) ?? 'Không thể tải danh sách Không gian làm việc');
      return [];
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    refreshWorkspaces();

    const handleAuthChange = () => {
      refreshWorkspaces();
    };
    window.addEventListener('tntask_auth_changed', handleAuthChange);
    return () => window.removeEventListener('tntask_auth_changed', handleAuthChange);
  }, [refreshWorkspaces]);

  const setActiveWorkspaceId = useCallback((id: string) => {
    setActiveWorkspaceIdState(id);
    localStorage.setItem(ACTIVE_WORKSPACE_KEY, id);
  }, []);

  const createWorkspace = useCallback(async (payload: CreateWorkspacePayload): Promise<WorkspaceDetail> => {
    const detail = await workspaceApi.createWorkspace(payload);
    await refreshWorkspaces();
    setActiveWorkspaceId(detail.id);
    return detail;
  }, [refreshWorkspaces, setActiveWorkspaceId]);

  const activeWorkspace = useMemo(() => {
    return workspaces.find((ws) => ws.id === activeWorkspaceId) || null;
  }, [workspaces, activeWorkspaceId]);

  const myRole: WorkspaceRole | null = activeWorkspace?.myRole || null;
  const isOwner = myRole === 'OWNER';
  const isManager = myRole === 'OWNER' || myRole === 'PROJECT_MANAGER';

  const value = useMemo(
    () => ({
      workspaces,
      activeWorkspace,
      activeWorkspaceId,
      setActiveWorkspaceId,
      isLoading,
      error,
      refreshWorkspaces,
      createWorkspace,
      isOwner,
      isManager,
    }),
    [
      workspaces,
      activeWorkspace,
      activeWorkspaceId,
      setActiveWorkspaceId,
      isLoading,
      error,
      refreshWorkspaces,
      createWorkspace,
      isOwner,
      isManager,
    ]
  );

  return <WorkspaceContext.Provider value={value}>{children}</WorkspaceContext.Provider>;
};

export const useWorkspace = (): WorkspaceContextType => {
  const context = useContext(WorkspaceContext);
  if (!context) {
    throw new Error('useWorkspace must be used within a WorkspaceProvider');
  }
  return context;
};
