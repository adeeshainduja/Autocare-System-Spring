import React, { createContext, useContext, useState, useEffect, useCallback } from 'react';
import { authService } from '../features/auth/services/authService';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [activeBranch, setActiveBranch] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  // Restore authentication state from session upon page reload
  const refreshUser = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await authService.getCurrentUser();
      if (data?.user) {
        setUser(data.user);
        setActiveBranch(data.activeBranch);
      } else {
        setUser(null);
        setActiveBranch(null);
      }
    } catch (err) {
      setUser(null);
      setActiveBranch(null);
      // 401 is normal for anonymous visitors
      if (err.response?.status !== 401) {
        setError(err.response?.data?.message || err.message);
      }
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    refreshUser();
  }, [refreshUser]);

  const login = async (email, password) => {
    setLoading(true);
    setError(null);
    try {
      const data = await authService.login(email, password);
      setUser(data.user);
      setActiveBranch(data.activeBranch);
      return data;
    } catch (err) {
      const msg = err.response?.data?.message || 'Login failed. Please check your credentials.';
      setError(msg);
      throw err;
    } finally {
      setLoading(false);
    }
  };

  const logout = async () => {
    try {
      await authService.logout();
    } catch (e) {
      // Clean up local state regardless
    } finally {
      setUser(null);
      setActiveBranch(null);
    }
  };

  const value = {
    user,
    activeBranch,
    setActiveBranch,
    loading,
    error,
    login,
    logout,
    refreshUser,
    isAuthenticated: !!user,
    isAdmin: user?.role === 'admin',
    isStaff: user?.role === 'staff',
    isSupervisor: user?.role === 'supervisor',
  };

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used within an AuthProvider');
  }
  return context;
}
