import { useState, useEffect, useCallback } from 'react';
import { healthService } from '../services/api';

/**
 * Custom hook to monitor backend connectivity and health state.
 */
export function useHealthCheck() {
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  const checkHealth = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const result = await healthService.getHealth();
      setData(result);
    } catch (err) {
      const message = err.response?.data?.message || err.message || 'Unable to connect to backend service';
      setError(message);
      setData(null);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    checkHealth();
  }, [checkHealth]);

  return { data, loading, error, refetch: checkHealth };
}
