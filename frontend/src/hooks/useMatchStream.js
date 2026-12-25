import { useEffect, useRef, useState, useCallback } from 'react';
import { apiRequest, WS_URL } from '../lib/api';

export function useMatchStream(matchId = 'demo') {
  const [match, setMatch] = useState(null);
  const [balls, setBalls] = useState([]);
  const [chat, setChat] = useState([]);
  const [leaderboard, setLeaderboard] = useState([]);
  const [wsStatus, setWsStatus] = useState('connecting');
  const [loading, setLoading] = useState(true);

  const lastSeqRef = useRef(0);
  const wsRef = useRef(null);
  const reconnectTimerRef = useRef(null);
  const unmountedRef = useRef(false);

  const refreshMatch = useCallback(async () => {
    try {
      const m = await apiRequest(`/api/matches/${matchId}`);
      if (!unmountedRef.current) {
        setMatch(m);
      }
    } catch {
      // silent retry on next ball
    }
  }, [matchId]);

  const hydrate = useCallback(async () => {
    try {
      const [matchData, ballsData, chatData, lbData] = await Promise.all([
        apiRequest(`/api/matches/${matchId}`),
        apiRequest(`/api/matches/${matchId}/balls?since=0`),
        apiRequest(`/api/matches/${matchId}/chat`),
        apiRequest(`/api/matches/${matchId}/leaderboard`),
      ]);

      if (unmountedRef.current) return;

      setMatch(matchData);
      const initialBalls = ballsData.balls || [];
      setBalls(initialBalls);
      if (initialBalls.length > 0) {
        lastSeqRef.current = initialBalls[initialBalls.length - 1].seq;
      } else {
        lastSeqRef.current = matchData.lastSeq || 0;
      }
      setChat(chatData.messages || []);
      setLeaderboard(lbData.leaderboard || []);
    } catch {
      // backend may be waking up from Render cold start
    } finally {
      if (!unmountedRef.current) {
        setLoading(false);
      }
    }
  }, [matchId]);

  useEffect(() => {
    unmountedRef.current = false;
    let attempt = 0;

    const connect = () => {
      if (unmountedRef.current) return;
      setWsStatus('connecting');

      const socket = new WebSocket(`${WS_URL}?matchId=${matchId}&since=${lastSeqRef.current}`);
      wsRef.current = socket;

      socket.onopen = () => {
        if (unmountedRef.current) return;
        attempt = 0;
        setWsStatus('live');
      };

      socket.onmessage = (event) => {
        if (unmountedRef.current) return;
        let payload;
        try {
          payload = JSON.parse(event.data);
        } catch {
          return;
        }

        if (payload.type === 'ball') {
          setBalls((prev) => {
            if (payload.seq === 1 && prev.length > 10) {
              lastSeqRef.current = 1;
              return [payload];
            }
            if (prev.some((b) => b.seq === payload.seq)) {
              return prev;
            }
            lastSeqRef.current = Math.max(lastSeqRef.current, payload.seq);
            return [...prev, payload];
          });
          refreshMatch();
        } else if (payload.type === 'commentary') {
          setBalls((prev) =>
            prev.map((b) => (b.seq === payload.seq ? { ...b, commentary: payload.text } : b))
          );
        } else if (payload.type === 'chat') {
          setChat((prev) => {
            if (prev.some((m) => m.id === payload.id)) return prev;
            return [...prev.slice(-49), payload];
          });
        } else if (payload.type === 'leaderboard_update') {
          setLeaderboard(payload.leaderboard || []);
        }
      };

      socket.onclose = () => {
        if (unmountedRef.current) return;
        setWsStatus('reconnecting');
        const delay = Math.min(1000 * 2 ** attempt, 8000);
        attempt += 1;
        reconnectTimerRef.current = setTimeout(connect, delay);
      };

      socket.onerror = () => {
        socket.close();
      };
    };

    hydrate().then(() => {
      connect();
    });

    return () => {
      unmountedRef.current = true;
      clearTimeout(reconnectTimerRef.current);
      if (wsRef.current) {
        wsRef.current.close();
      }
    };
  }, [matchId, hydrate, refreshMatch]);

  return {
    match,
    balls,
    chat,
    setChat,
    leaderboard,
    wsStatus,
    loading,
    refreshMatch,
  };
}