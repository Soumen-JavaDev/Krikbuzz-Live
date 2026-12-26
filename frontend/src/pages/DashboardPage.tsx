import { useCallback, useEffect, useMemo, useRef, useState, type FormEvent } from 'react';
import {
  AlertTriangle,
  Bell,
  BellOff,
  ClipboardList,
  MessageSquare,
  Mic,
  MicOff,
  Play,
  RefreshCw,
  Send,
  Sparkles,
  Trophy,
  WifiOff,
  Zap,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { ApiError, api } from '../lib/api';
import { buildWsUrl, formatBallLabel, formatOvers, formatRunRate, formatShortTime, splitMatchTeams } from '../lib/cricket';
import type {
  BallEvent,
  ChatEvent,
  ChatMessage,
  InningsScorecard,
  InningsSummary,
  LeaderboardEntry,
  MatchSummary,
  PredictionBucket,
  PredictionRecord,
} from '../types/match';

type MobileTab = 'score' | 'feed' | 'predict' | 'chat' | 'ask';

const OFFLINE_CACHE_KEY = 'krikbuzz_offline_snapshot_v1';

interface SpeechRecognitionInstance {
  lang: string;
  interimResults: boolean;
  maxAlternatives: number;
  start(): void;
  stop(): void;
  onresult: ((event: { results: ArrayLike<ArrayLike<{ transcript: string }>> }) => void) | null;
  onerror: (() => void) | null;
  onend: (() => void) | null;
}

type SpeechRecognitionCtor = new () => SpeechRecognitionInstance;

function getSpeechRecognition(): SpeechRecognitionCtor | null {
  const win = window as unknown as {
    SpeechRecognition?: SpeechRecognitionCtor;
    webkitSpeechRecognition?: SpeechRecognitionCtor;
  };
  return win.SpeechRecognition ?? win.webkitSpeechRecognition ?? null;
}

export function DashboardPage() {
  const { user } = useAuth();
  const [matches, setMatches] = useState<MatchSummary[]>([]);
  const [activeMatchId, setActiveMatchId] = useState('demo');
  const [mobileTab, setMobileTab] = useState<MobileTab>('score');

  const [matchStatus, setMatchStatus] = useState<'loading' | 'ready' | 'error'>('loading');
  const [matchError, setMatchError] = useState<string | null>(null);
  const [isOffline, setIsOffline] = useState(!navigator.onLine);
  const [match, setMatch] = useState<MatchSummary | null>(null);
  const [balls, setBalls] = useState<BallEvent[]>([]);
  const [scorecard, setScorecard] = useState<InningsScorecard | null>(null);
  const [summaries, setSummaries] = useState<InningsSummary[]>([]);
  const [commentary, setCommentary] = useState<{ text: string; source?: string | null } | null>(null);
  const [wicketBanner, setWicketBanner] = useState<string | null>(null);

  // Ask the match + voice
  const [question, setQuestion] = useState('');
  const [answer, setAnswer] = useState<string | null>(null);
  const [askError, setAskError] = useState<string | null>(null);
  const [asking, setAsking] = useState(false);
  const [listening, setListening] = useState(false);
  const recognitionRef = useRef<SpeechRecognitionInstance | null>(null);
  const speechSupported = useMemo(() => Boolean(getSpeechRecognition()), []);

  // Predictions + leaderboard
  const [leaderboard, setLeaderboard] = useState<LeaderboardEntry[]>([]);
  const [leaderboardError, setLeaderboardError] = useState<string | null>(null);
  const [myPredictions, setMyPredictions] = useState<PredictionRecord[]>([]);
  const [predictionBucket, setPredictionBucket] = useState<PredictionBucket | ''>('');
  const [predictionMessage, setPredictionMessage] = useState<string | null>(null);
  const [predictionError, setPredictionError] = useState<string | null>(null);
  const [submittingPrediction, setSubmittingPrediction] = useState(false);

  // Fan chat
  const [chatMessages, setChatMessages] = useState<ChatMessage[]>([]);
  const [chatText, setChatText] = useState('');
  const [chatStatus, setChatStatus] = useState<'loading' | 'ready' | 'error'>('loading');
  const [chatError, setChatError] = useState<string | null>(null);
  const [sendingChat, setSendingChat] = useState(false);
  const chatEndRef = useRef<HTMLDivElement | null>(null);

  // Simulate (admin)
  const [simulating, setSimulating] = useState(false);
  const [simError, setSimError] = useState<string | null>(null);

  // Notifications
  const [alertsEnabled, setAlertsEnabled] = useState(
    () => typeof Notification !== 'undefined' && Notification.permission === 'granted'
  );

  // Live WS state
  const [connection, setConnection] = useState<'connecting' | 'live' | 'reconnecting' | 'disconnected'>('connecting');
  const lastSequence = useRef(0);
  const latestCommentarySequence = useRef(0);
  const initialReplayDone = useRef(false);
  const socketRef = useRef<WebSocket | null>(null);
  const reconnectTimer = useRef<number | null>(null);
  const replayTimer = useRef<number | null>(null);
  const alertsRef = useRef(alertsEnabled);
  alertsRef.current = alertsEnabled;

  // Track online/offline for PWA banner
  useEffect(() => {
    const onOnline = () => setIsOffline(false);
    const onOffline = () => setIsOffline(true);
    window.addEventListener('online', onOnline);
    window.addEventListener('offline', onOffline);
    return () => {
      window.removeEventListener('online', onOnline);
      window.removeEventListener('offline', onOffline);
    };
  }, []);

  // Load match list
  useEffect(() => {
    api
      .matches()
      .then((list) => {
        if (list.length > 0) setMatches(list);
      })
      .catch(() => undefined);
  }, []);

  // Persist public offline scorecard snapshot (never stores JWT)
  const saveOfflineSnapshot = useCallback((nextMatch: MatchSummary, nextBalls: BallEvent[]) => {
    try {
      localStorage.setItem(
        OFFLINE_CACHE_KEY,
        JSON.stringify({ match: nextMatch, balls: nextBalls.slice(-18), savedAt: Date.now() })
      );
    } catch {
      // Storage quota errors are non-fatal.
    }
  }, []);

  const triggerWicketAlert = useCallback((ball: BallEvent) => {
    const who = ball.batterName ? `${ball.batterName} out` : 'Wicket fallen';
    const how = ball.dismissalType ? ` (${ball.dismissalType.toLowerCase().replace('_', ' ')})` : '';
    const detail = `${ball.overNumber}.${ball.ballNumber} · ${who}${how}`;
    setWicketBanner(detail);
    window.setTimeout(() => setWicketBanner((prev) => (prev === detail ? null : prev)), 6000);

    if (alertsRef.current && typeof Notification !== 'undefined' && Notification.permission === 'granted') {
      try {
        new Notification('WICKET! — Krikbuzz Live', {
          body: detail,
          icon: '/icon.svg',
          tag: `wicket-${ball.seq}`,
        });
      } catch {
        // Notification API may be restricted on some mobile browsers.
      }
    }
  }, []);

  const toggleWicketAlerts = async () => {
    if (alertsEnabled) {
      setAlertsEnabled(false);
      return;
    }
    if (typeof Notification === 'undefined') {
      setSimError('Browser notifications are not supported on this device.');
      return;
    }
    if (Notification.permission === 'granted') {
      setAlertsEnabled(true);
      return;
    }
    const result = await Notification.requestPermission();
    setAlertsEnabled(result === 'granted');
  };

  // Main match data + WebSocket replay effect
  useEffect(() => {
    let active = true;
    lastSequence.current = 0;
    latestCommentarySequence.current = 0;
    initialReplayDone.current = false;
    setMatchStatus('loading');
    setBalls([]);
    setCommentary(null);

    const loadMatch = async () => {
      try {
        const [matchResponse, replay, sc, sumList] = await Promise.all([
          api.match(activeMatchId),
          api.matchBalls(activeMatchId, lastSequence.current),
          api.scorecard(activeMatchId).catch(() => null),
          api.summaries(activeMatchId).catch(() => []),
        ]);
        if (!active) return;
        setMatch(matchResponse);
        setMatchStatus('ready');
        setMatchError(null);
        if (sc) setScorecard(sc);
        if (Array.isArray(sumList)) setSummaries(sumList);

        let mergedBalls: BallEvent[] = [];
        if (replay.balls.length > 0) {
          setBalls((current) => {
            const merged = new Map(current.map((ball) => [ball.seq, ball]));
            replay.balls.forEach((ball) => merged.set(ball.seq, ball));
            mergedBalls = Array.from(merged.values()).sort((a, b) => a.seq - b.seq).slice(-40);
            return mergedBalls;
          });
          const latestCommentaryBall = [...replay.balls].reverse().find((ball) => ball.commentary);
          if (latestCommentaryBall && latestCommentaryBall.seq >= latestCommentarySequence.current) {
            latestCommentarySequence.current = latestCommentaryBall.seq;
            setCommentary({
              text: latestCommentaryBall.commentary ?? '',
              source: latestCommentaryBall.commentarySource,
            });
          }
          lastSequence.current = Math.max(lastSequence.current, replay.balls.at(-1)?.seq ?? 0);
        }
        saveOfflineSnapshot(matchResponse, mergedBalls.length > 0 ? mergedBalls : replay.balls);
        initialReplayDone.current = true;
      } catch (error) {
        if (!active) return;
        // Try offline snapshot fallback
        try {
          const cached = localStorage.getItem(OFFLINE_CACHE_KEY);
          if (cached) {
            const parsed = JSON.parse(cached) as { match?: MatchSummary; balls?: BallEvent[] };
            if (parsed.match && parsed.match.id === activeMatchId) {
              setMatch(parsed.match);
              setBalls(parsed.balls ?? []);
              setMatchStatus('ready');
              setMatchError('Showing offline saved scorecard while reconnecting.');
              return;
            }
          }
        } catch {
          // Ignore invalid cache.
        }
        setMatchStatus('error');
        setMatchError(error instanceof Error ? error.message : 'Unable to load the live match.');
      }
    };

    const loadChat = async () => {
      try {
        const messages = await api.chatMessages(activeMatchId);
        if (!active) return;
        setChatMessages(messages);
        setChatStatus('ready');
        setChatError(null);
      } catch (error) {
        if (!active) return;
        setChatStatus('error');
        setChatError(error instanceof Error ? error.message : 'Unable to load match chat.');
      }
    };

    const loadLeaderboardAndPredictions = async () => {
      try {
        const entries = await api.leaderboard(activeMatchId);
        if (active) {
          setLeaderboard(entries);
          setLeaderboardError(null);
        }
      } catch (error) {
        if (active) {
          setLeaderboardError(error instanceof Error ? error.message : 'Unable to load leaderboard.');
        }
      }
      try {
        const mine = await api.myPredictions(activeMatchId);
        if (active) setMyPredictions(mine);
      } catch {
        // Non-fatal if user has no predictions yet.
      }
    };

    const refreshScorecard = () => {
      api
        .scorecard(activeMatchId)
        .then((sc) => {
          if (active) setScorecard(sc);
        })
        .catch(() => undefined);
    };

    const connect = () => {
      setConnection(socketRef.current?.readyState === WebSocket.OPEN ? 'live' : 'connecting');
      const socket = new WebSocket(buildWsUrl(activeMatchId, lastSequence.current));
      socketRef.current = socket;

      socket.onopen = () => {
        if (active) setConnection('live');
      };
      socket.onmessage = (event) => {
        try {
          const data = JSON.parse(event.data) as BallEvent | ChatEvent | InningsSummary;
          if (data.type === 'chat' && 'message' in data) {
            setChatMessages((current) => {
              if (current.some((message) => message.id === data.message.id)) return current;
              return [...current, data.message].slice(-50);
            });
            return;
          }
          if (data.type === 'innings_summary' && 'highlights' in data) {
            setSummaries((current) => {
              const filtered = current.filter((s) => s.id !== data.id);
              return [data, ...filtered].slice(0, 6);
            });
            return;
          }
          const ball = data as BallEvent;
          if (ball.type === 'commentary') {
            if (ball.seq >= latestCommentarySequence.current) {
              latestCommentarySequence.current = ball.seq;
              setCommentary({ text: ball.commentary ?? '', source: ball.source });
            }
            setBalls((current) =>
              current.map((item) =>
                item.seq === ball.seq
                  ? { ...item, commentary: ball.commentary, commentarySource: ball.source }
                  : item
              )
            );
            return;
          }
          if (ball.type && ball.type !== 'ball') return;
          if (!ball.seq || ball.seq <= lastSequence.current) return;
          lastSequence.current = ball.seq;

          if (ball.commentary && ball.seq >= latestCommentarySequence.current) {
            latestCommentarySequence.current = ball.seq;
            setCommentary({ text: ball.commentary, source: ball.commentarySource });
          }

          if (ball.wicket && initialReplayDone.current) {
            triggerWicketAlert(ball);
          }

          setBalls((current) => {
            const next = [...current.filter((item) => item.seq !== ball.seq), ball].slice(-40);
            return next;
          });

          setMatch((current) => {
            if (!current) return current;
            const sameCycleInnings =
              (ball.cycle ?? current.cycle ?? 1) === (current.cycle ?? 1) &&
              ball.innings === current.currentInnings;
            const isLegal = ball.extraType !== 'WIDE' && ball.extraType !== 'NO_BALL';
            const nextMatch: MatchSummary = {
              ...current,
              cycle: ball.cycle ?? current.cycle,
              currentInnings: ball.innings,
              firstInningsRuns:
                !sameCycleInnings && ball.innings === 2
                  ? current.totalRuns
                  : !sameCycleInnings && ball.innings === 1
                    ? null
                    : current.firstInningsRuns,
              firstInningsWickets:
                !sameCycleInnings && ball.innings === 2
                  ? current.totalWickets
                  : !sameCycleInnings && ball.innings === 1
                    ? null
                    : current.firstInningsWickets,
              totalRuns: sameCycleInnings ? current.totalRuns + ball.totalRuns : ball.totalRuns,
              totalWickets: sameCycleInnings
                ? current.totalWickets + (ball.wicket ? 1 : 0)
                : ball.wicket
                  ? 1
                  : 0,
              legalBalls: sameCycleInnings
                ? current.legalBalls + (isLegal ? 1 : 0)
                : isLegal
                  ? 1
                  : 0,
              currentOverStarted: sameCycleInnings
                ? isLegal && (current.legalBalls + 1) % 6 === 0
                  ? false
                  : true
                : true,
              currentBatter: ball.batterName ?? current.currentBatter,
              currentBowler: ball.bowlerName ?? current.currentBowler,
              fours: sameCycleInnings
                ? (current.fours ?? 0) + (ball.runs === 4 ? 1 : 0)
                : ball.runs === 4
                  ? 1
                  : 0,
              sixes: sameCycleInnings
                ? (current.sixes ?? 0) + (ball.runs === 6 ? 1 : 0)
                : ball.runs === 6
                  ? 1
                  : 0,
              extrasTotal: sameCycleInnings
                ? (current.extrasTotal ?? 0) + (ball.extras ?? 0)
                : ball.extras ?? 0,
            };
            return nextMatch;
          });

          refreshScorecard();
          const legalDelivery = ball.extraType !== 'WIDE' && ball.extraType !== 'NO_BALL';
          if (ball.wicket || (legalDelivery && ball.ballNumber === 6)) {
            void loadLeaderboardAndPredictions();
          }
          if (!initialReplayDone.current) {
            initialReplayDone.current = true;
          }
        } catch {
          // Ignore malformed frames; HTTP replay remains available.
        }
      };
      socket.onerror = () => {
        if (active) setConnection('reconnecting');
      };
      socket.onclose = () => {
        if (!active) return;
        setConnection('reconnecting');
        void loadMatch();
        void loadChat();
        if (reconnectTimer.current) window.clearTimeout(reconnectTimer.current);
        reconnectTimer.current = window.setTimeout(connect, 1500);
      };
    };

    void loadMatch();
    void loadChat();
    void loadLeaderboardAndPredictions();
    replayTimer.current = window.setInterval(() => {
      if (socketRef.current?.readyState !== WebSocket.OPEN) {
        void loadMatch();
      }
    }, 5000);
    connect();

    return () => {
      active = false;
      socketRef.current?.close();
      if (reconnectTimer.current) window.clearTimeout(reconnectTimer.current);
      if (replayTimer.current) window.clearInterval(replayTimer.current);
    };
  }, [activeMatchId, saveOfflineSnapshot, triggerWicketAlert]);

  useEffect(() => {
    chatEndRef.current?.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
  }, [chatMessages.length]);

  const teams = splitMatchTeams(match?.name ?? 'India vs Australia');
  const overs = formatOvers(match?.legalBalls ?? 0);
  const runRate = formatRunRate(match?.totalRuns ?? 0, match?.legalBalls ?? 0);
  const currentOverNumber = match ? Math.floor(match.legalBalls / 6) + 1 : 1;

  // Accurate prediction over locking: accounts for wides/no-balls at ball 0 and caps at over 20.
  const currentOverBalls = useMemo(() => {
    if (!match) return [];
    const currentCycle = match.cycle ?? 1;
    return balls.filter(
      (b) =>
        (b.cycle ?? currentCycle) === currentCycle &&
        b.innings === match.currentInnings &&
        b.overNumber === currentOverNumber
    );
  }, [balls, match, currentOverNumber]);

  const overStarted = Boolean(match?.currentOverStarted) || currentOverBalls.length > 0;
  const rawTargetOver = overStarted ? currentOverNumber + 1 : currentOverNumber;
  const targetOver = Math.min(20, rawTargetOver);
  const predictionsClosedForInnings =
    !match || match.status !== 'LIVE' || rawTargetOver > 20;

  const targetScore =
    match?.currentInnings === 2 && match.firstInningsRuns != null
      ? match.firstInningsRuns + 1
      : null;

  const handleSimulate = async () => {
    if (simulating) return;
    setSimulating(true);
    setSimError(null);
    try {
      await api.simulateBall(activeMatchId);
    } catch (error) {
      setSimError(error instanceof Error ? error.message : 'Unable to simulate delivery.');
    } finally {
      setSimulating(false);
    }
  };

  const submitPrediction = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!match || !predictionBucket || submittingPrediction || predictionsClosedForInnings) return;
    setSubmittingPrediction(true);
    setPredictionMessage(null);
    setPredictionError(null);
    try {
      const saved = await api.submitPrediction(activeMatchId, {
        innings: match.currentInnings,
        over: targetOver,
        bucket: predictionBucket,
      });
      setPredictionMessage(`Locked in ${predictionBucket} runs for Innings ${match.currentInnings}, Over ${targetOver}.`);
      setMyPredictions((current) => [saved, ...current]);
      setPredictionBucket('');
    } catch (error) {
      setPredictionError(error instanceof Error ? error.message : 'Unable to submit prediction.');
    } finally {
      setSubmittingPrediction(false);
    }
  };

  const sendChat = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const text = chatText.trim();
    if (!text || sendingChat) return;
    setSendingChat(true);
    setChatError(null);
    try {
      const message = await api.sendChat(activeMatchId, text);
      setChatMessages((current) => {
        if (current.some((item) => item.id === message.id)) return current;
        return [...current, message].slice(-50);
      });
      setChatText('');
      setChatStatus('ready');
    } catch (error) {
      if (error instanceof ApiError && error.status === 422) {
        setChatError('Blocked by moderation (HTTP 422). Please keep banter respectful.');
      } else if (error instanceof ApiError && error.status === 429) {
        setChatError('Slow down! Rate limit is 5 messages per 10 seconds.');
      } else {
        setChatError(error instanceof Error ? error.message : 'Unable to send chat message.');
      }
    } finally {
      setSendingChat(false);
    }
  };

  const submitAsk = async (query: string) => {
    const trimmed = query.trim();
    if (!trimmed || asking) return;
    setAsking(true);
    setAskError(null);
    setAnswer(null);
    try {
      const response = await api.askMatch(activeMatchId, trimmed);
      setAnswer(response.answer);
    } catch (error) {
      setAskError(error instanceof Error ? error.message : 'Unable to answer right now.');
    } finally {
      setAsking(false);
    }
  };

  const handleAskSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    void submitAsk(question);
  };

  const toggleVoiceInput = () => {
    const SpeechCtor = getSpeechRecognition();
    if (!SpeechCtor) {
      setAskError('Voice input is not supported in this browser.');
      return;
    }
    if (listening && recognitionRef.current) {
      recognitionRef.current.stop();
      setListening(false);
      return;
    }
    const recognition = new SpeechCtor();
    recognition.lang = 'en-IN';
    recognition.interimResults = false;
    recognition.maxAlternatives = 1;
    recognition.onresult = (event) => {
      const transcript = event.results[0]?.[0]?.transcript ?? '';
      if (transcript) {
        setQuestion(transcript);
        void submitAsk(transcript);
      }
    };
    recognition.onerror = () => {
      setListening(false);
      setAskError('Could not capture voice. Please try typing your question.');
    };
    recognition.onend = () => {
      setListening(false);
    };
    recognitionRef.current = recognition;
    setAskError(null);
    setListening(true);
    recognition.start();
  };

  const renderBallChip = (ball: BallEvent) => {
    const isExtra = ball.extraType && ball.extraType !== 'NONE';
    const styles = ball.wicket
      ? 'bg-crimson text-chalk border-crimson-deep'
      : ball.runs === 6
        ? 'bg-brass text-pitch border-brass font-extrabold'
        : ball.runs === 4
          ? 'bg-turf text-chalk border-turf-deep'
          : isExtra
            ? 'bg-brass-soft text-pitch border-dashed border-brass'
            : ball.totalRuns === 0
              ? 'bg-paper-deep text-ink-soft border-rule-strong'
              : 'bg-sheet text-pitch border-pitch/30';
    return (
      <div
        key={ball.seq}
        className={`animate-ball-pop flex h-10 min-w-10 items-center justify-center rounded-full border-2 px-1.5 font-mono text-xs font-bold tabular shadow-sm ${styles}`}
        title={`Seq #${ball.seq} · Over ${ball.overNumber}.${ball.ballNumber}${ball.batterName ? ` · ${ball.batterName}` : ''}`}
      >
        {formatBallLabel(ball)}
      </div>
    );
  };

  const showSection = (tab: MobileTab) =>
    mobileTab === tab ? 'block' : 'hidden lg:block';

  return (
    <main className="mx-auto max-w-7xl px-3 pb-24 pt-4 sm:px-6 lg:pb-10 lg:pt-6">
      {/* Offline / Wicket Alert Banners */}
      {isOffline && (
        <div
          role="status"
          className="mb-4 flex items-center gap-2 rounded border border-brass bg-brass-soft px-4 py-2 text-xs font-semibold text-pitch"
        >
          <WifiOff className="h-4 w-4 text-brass" aria-hidden="true" />
          Offline mode — showing last saved scorecard. Live updates resume automatically when signal returns.
        </div>
      )}

      {wicketBanner && (
        <div
          role="alert"
          className="mb-4 flex items-center justify-between gap-3 rounded border-2 border-crimson-deep bg-crimson px-4 py-2.5 text-chalk shadow-md animate-ball-pop"
        >
          <span className="flex items-center gap-2 font-display text-xl font-extrabold uppercase tracking-wider">
            <Zap className="h-5 w-5 text-brass" aria-hidden="true" />
            Wicket! — <span className="font-sans text-sm font-semibold normal-case">{wicketBanner}</span>
          </span>
          <button
            type="button"
            onClick={() => setWicketBanner(null)}
            className="text-xs font-bold uppercase tracking-wider text-chalk/80 hover:text-chalk"
          >
            Dismiss
          </button>
        </div>
      )}

      {/* Control Bar: Match Selector + Live Status + Alerts + Admin Simulate */}
      <div className="mb-4 flex flex-wrap items-center justify-between gap-3 border-b border-rule pb-3">
        <div className="flex flex-wrap items-center gap-2">
          {matches.length > 1 ? (
            <label className="sr-only" htmlFor="match-select">Select match</label>
          ) : null}
          {matches.length > 1 ? (
            <select
              id="match-select"
              value={activeMatchId}
              onChange={(e) => setActiveMatchId(e.target.value)}
              className="rounded border border-rule-strong bg-sheet px-3 py-1.5 text-xs font-bold uppercase tracking-wider text-pitch"
            >
              {matches.map((m) => (
                <option key={m.id} value={m.id}>
                  {m.name} ({m.status})
                </option>
              ))}
            </select>
          ) : (
            <span className="font-mono text-[11px] font-bold uppercase tracking-[0.16em] text-ink-muted">
              MATCH ID: <strong className="text-pitch">{activeMatchId}</strong>
            </span>
          )}

          <span
            className={`inline-flex items-center gap-1.5 rounded px-2.5 py-1 font-mono text-[11px] font-bold uppercase tracking-wider ${
              connection === 'live'
                ? 'bg-turf text-chalk'
                : 'bg-brass text-pitch'
            }`}
            aria-live="polite"
          >
            <span className={`h-1.5 w-1.5 rounded-full bg-current ${connection === 'live' ? 'animate-live-dot' : ''}`} />
            {connection === 'live' ? 'Live Sync' : 'Reconnecting'}
          </span>

          <span className="hidden rounded border border-rule bg-sheet px-2 py-1 font-mono text-[11px] text-ink-muted tabular sm:inline">
            SEQ #{lastSequence.current}
          </span>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            onClick={() => void toggleWicketAlerts()}
            className={`inline-flex cursor-pointer items-center gap-1.5 rounded border px-2.5 py-1 text-xs font-semibold transition ${
              alertsEnabled
                ? 'border-crimson bg-crimson text-chalk'
                : 'border-rule-strong bg-sheet text-ink-muted hover:border-pitch hover:text-pitch'
            }`}
            aria-pressed={alertsEnabled}
          >
            {alertsEnabled ? <Bell className="h-3.5 w-3.5" aria-hidden="true" /> : <BellOff className="h-3.5 w-3.5" aria-hidden="true" />}
            {alertsEnabled ? 'Wicket Alerts On' : 'Wicket Alerts'}
          </button>

          {user?.role === 'ADMIN' && (
            <button
              type="button"
              onClick={() => void handleSimulate()}
              disabled={simulating}
              className="inline-flex cursor-pointer items-center gap-1.5 rounded bg-turf px-3 py-1 text-xs font-bold uppercase tracking-wider text-chalk transition hover:bg-turf-deep disabled:cursor-not-allowed disabled:opacity-50"
            >
              {simulating ? <RefreshCw className="h-3.5 w-3.5 animate-spin" aria-hidden="true" /> : <Play className="h-3.5 w-3.5" aria-hidden="true" />}
              {simulating ? 'Bowling...' : 'Bowl Ball'}
            </button>
          )}
        </div>
      </div>

      {simError && (
        <p className="mb-3 flex items-center gap-2 text-xs font-semibold text-crimson" role="alert">
          <AlertTriangle className="h-4 w-4" aria-hidden="true" />
          {simError}
        </p>
      )}

      {/* Hero Stadium Scoreboard */}
      <section
        aria-label="Live cricket scoreboard"
        className="mb-5 overflow-hidden rounded border-2 border-pitch bg-pitch text-chalk shadow-md"
      >
        {matchStatus === 'loading' && (
          <div className="p-6 text-sm text-chalk/75" role="status">
            Tuning into live feed...
          </div>
        )}
        {matchStatus === 'error' && !match && (
          <div className="flex items-center justify-between gap-4 p-6 text-sm text-leather-tint" role="alert">
            <span>{matchError ?? 'Live match is currently unavailable.'}</span>
            <button
              type="button"
              onClick={() => window.location.reload()}
              className="rounded border border-chalk/30 px-3 py-1 text-xs font-bold uppercase tracking-wider text-chalk hover:bg-pitch-soft"
            >
              Retry
            </button>
          </div>
        )}

        {match && (
          <>
            <div className="pitch-stripes px-5 pb-4 pt-5 sm:px-7">
              <div className="flex flex-wrap items-start justify-between gap-4">
                <div>
                  <div className="flex items-center gap-2 font-mono text-[11px] font-semibold uppercase tracking-[0.18em] text-brass">
                    <span>Innings {match.currentInnings}</span>
                    <span>·</span>
                    <span>Cycle {match.cycle ?? 1}</span>
                    <span>·</span>
                    <span>{match.status}</span>
                  </div>
                  <h1 className="mt-1 font-display text-3xl font-extrabold uppercase tracking-wide text-chalk sm:text-5xl">
                    {teams.teamA} <span className="text-chalk/45">vs</span> {teams.teamB || 'XI'}
                  </h1>
                </div>

                <div className="text-right">
                  <div className="font-display text-6xl font-extrabold leading-none tracking-tight text-chalk tabular sm:text-7xl">
                    {match.totalRuns}
                    <span className="text-brass">/</span>
                    <span className="text-crimson">{match.totalWickets}</span>
                  </div>
                  <div className="mt-1 font-mono text-sm font-semibold text-chalk/85 tabular">
                    {overs} ov <span className="mx-1.5 text-chalk/35">|</span>
                    <span className="text-brass">CRR {runRate}</span>
                  </div>
                </div>
              </div>

              {targetScore !== null && (
                <div className="mt-3 inline-flex items-center gap-2 rounded bg-brass/20 px-3 py-1 font-mono text-xs font-semibold text-brass tabular">
                  1st Inn: {match.firstInningsRuns}/{match.firstInningsWickets ?? 0} · Target {targetScore} · Need{' '}
                  {Math.max(0, targetScore - match.totalRuns)} runs
                </div>
              )}

              {/* Crease & Stat Strip */}
              <div className="mt-5 grid grid-cols-2 gap-3 border-t border-chalk/15 pt-4 sm:grid-cols-5">
                <div>
                  <p className="font-mono text-[10px] uppercase tracking-widest text-chalk/55">Batter</p>
                  <p className="truncate text-sm font-semibold text-chalk">
                    {match.currentBatter ?? '—'}
                  </p>
                </div>
                <div>
                  <p className="font-mono text-[10px] uppercase tracking-widest text-chalk/55">Bowler</p>
                  <p className="truncate text-sm font-semibold text-chalk">
                    {match.currentBowler ?? '—'}
                  </p>
                </div>
                <div>
                  <p className="font-mono text-[10px] uppercase tracking-widest text-chalk/55">Fours</p>
                  <p className="font-mono text-base font-bold text-chalk tabular">{match.fours ?? scorecard?.fours ?? 0}</p>
                </div>
                <div>
                  <p className="font-mono text-[10px] uppercase tracking-widest text-chalk/55">Sixes</p>
                  <p className="font-mono text-base font-bold text-brass tabular">{match.sixes ?? scorecard?.sixes ?? 0}</p>
                </div>
                <div>
                  <p className="font-mono text-[10px] uppercase tracking-widest text-chalk/55">Extras</p>
                  <p className="font-mono text-base font-bold text-chalk tabular">{match.extrasTotal ?? scorecard?.extrasTotal ?? 0}</p>
                </div>
              </div>
            </div>

            {/* Live AI Commentary Ticker Strip */}
            <div className="flex items-center gap-3 border-t border-chalk/15 bg-pitch-soft px-5 py-2.5 sm:px-7">
              <span className="inline-flex shrink-0 items-center gap-1.5 rounded bg-brass px-2 py-0.5 font-mono text-[10px] font-bold uppercase tracking-wider text-pitch">
                <Sparkles className="h-3 w-3" aria-hidden="true" />
                {commentary?.source === 'AI' ? 'AI Comm' : 'Commentary'}
              </span>
              <p className="min-w-0 truncate text-sm text-chalk/95" aria-live="polite">
                {commentary?.text ?? 'Waiting for the next delivery commentary...'}
              </p>
            </div>
          </>
        )}
      </section>

      {/* Main Editorial Grid */}
      <div className="grid gap-5 lg:grid-cols-[1.25fr_0.95fr]">
        {/* LEFT COLUMN: Score Strip, Mini Scorecard, Summaries, Ball Feed */}
        <div className="space-y-5">
          {/* This Over + Recent Balls */}
          <section className={`sheet-card rounded p-5 ${showSection('score')}`} aria-label="Recent deliveries">
            <div className="flex items-center justify-between">
              <h2 className="font-display text-xl font-bold uppercase tracking-wide text-pitch">
                Over Timeline
              </h2>
              <span className="font-mono text-xs text-ink-muted tabular">
                Over {currentOverNumber} · {balls.length} tracked
              </span>
            </div>
            <div className="mt-4 flex flex-wrap gap-2">
              {balls.length === 0 ? (
                <p className="text-sm text-ink-soft">Waiting for the first delivery...</p>
              ) : (
                [...balls].slice(-12).map(renderBallChip)
              )}
            </div>
          </section>

          {/* Mini Scorecard (Batting & Bowling) */}
          <section className={`sheet-card rounded overflow-hidden ${showSection('score')}`} aria-label="Innings scorecard">
            <div className="flex items-center justify-between border-b border-rule bg-paper-deep px-5 py-2.5">
              <h2 className="inline-flex items-center gap-2 font-display text-xl font-bold uppercase tracking-wide text-pitch">
                <ClipboardList className="h-4 w-4 text-turf" aria-hidden="true" />
                Match Scorecard
              </h2>
              <span className="font-mono text-[11px] font-semibold uppercase text-ink-muted">
                Innings {match?.currentInnings ?? 1}
              </span>
            </div>

            {!scorecard || (scorecard.batters.length === 0 && scorecard.bowlers.length === 0) ? (
              <p className="p-5 text-sm text-ink-soft">Player figures appear as deliveries are recorded.</p>
            ) : (
              <div className="divide-y divide-rule">
                <div className="overflow-x-auto">
                  <table className="w-full text-left text-xs">
                    <thead className="bg-paper/60 font-mono text-[10px] uppercase tracking-wider text-ink-muted">
                      <tr>
                        <th className="px-4 py-2 font-semibold">Batter</th>
                        <th className="px-2 py-2 text-right font-semibold">R</th>
                        <th className="px-2 py-2 text-right font-semibold">B</th>
                        <th className="px-2 py-2 text-right font-semibold">4s</th>
                        <th className="px-2 py-2 text-right font-semibold">6s</th>
                        <th className="px-4 py-2 text-right font-semibold">SR</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-rule/70 tabular">
                      {scorecard.batters.slice(0, 6).map((b) => (
                        <tr key={b.name} className="hover:bg-paper/40">
                          <td className="px-4 py-2 font-semibold text-pitch">
                            {b.name}
                            {!b.out && <span className="ml-1 text-turf">*</span>}
                          </td>
                          <td className="px-2 py-2 text-right font-mono font-bold text-pitch">{b.runs}</td>
                          <td className="px-2 py-2 text-right font-mono text-ink-muted">{b.ballsFaced}</td>
                          <td className="px-2 py-2 text-right font-mono text-ink-muted">{b.fours}</td>
                          <td className="px-2 py-2 text-right font-mono text-brass">{b.sixes}</td>
                          <td className="px-4 py-2 text-right font-mono text-ink-muted">
                            {b.ballsFaced === 0 ? '0.0' : ((b.runs * 100) / b.ballsFaced).toFixed(1)}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>

                <div className="overflow-x-auto">
                  <table className="w-full text-left text-xs">
                    <thead className="bg-paper/60 font-mono text-[10px] uppercase tracking-wider text-ink-muted">
                      <tr>
                        <th className="px-4 py-2 font-semibold">Bowler</th>
                        <th className="px-2 py-2 text-right font-semibold">O</th>
                        <th className="px-2 py-2 text-right font-semibold">R</th>
                        <th className="px-2 py-2 text-right font-semibold">W</th>
                        <th className="px-4 py-2 text-right font-semibold">Econ</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-rule/70 tabular">
                      {scorecard.bowlers.slice(0, 5).map((b) => (
                        <tr key={b.name} className="hover:bg-paper/40">
                          <td className="px-4 py-2 font-semibold text-pitch">{b.name}</td>
                          <td className="px-2 py-2 text-right font-mono text-ink-muted">{formatOvers(b.legalBalls)}</td>
                          <td className="px-2 py-2 text-right font-mono text-ink-muted">{b.runsConceded}</td>
                          <td className="px-2 py-2 text-right font-mono font-bold text-crimson">{b.wickets}</td>
                          <td className="px-4 py-2 text-right font-mono text-ink-muted">
                            {b.legalBalls === 0 ? '0.00' : ((b.runsConceded * 6) / b.legalBalls).toFixed(2)}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </div>
            )}
          </section>

          {/* G2: Innings Summaries (3 Highlights Tear-Sheets) */}
          {summaries.length > 0 && (
            <section className={`space-y-3 ${showSection('score')}`} aria-label="Innings summaries">
              {summaries.slice(0, 2).map((sum) => (
                <article
                  key={sum.id}
                  className="sheet-card rounded border-l-4 border-l-brass p-5"
                >
                  <div className="flex items-center justify-between gap-2">
                    <h3 className="font-display text-lg font-extrabold uppercase tracking-wide text-pitch">
                      Innings {sum.innings} Report · {sum.totalRuns}/{sum.totalWickets}{' '}
                      <span className="font-mono text-xs font-medium text-ink-muted">
                        ({formatOvers(sum.legalBalls)} ov)
                      </span>
                    </h3>
                    <span className="rounded bg-brass-soft px-2 py-0.5 font-mono text-[10px] font-bold uppercase text-pitch">
                      {sum.source === 'AI' ? 'AI Summary' : 'Match Stats'}
                    </span>
                  </div>
                  <ul className="mt-3 space-y-1.5 text-sm text-ink-muted">
                    {sum.highlights.map((h, i) => (
                      <li key={`${sum.id}-${i}`} className="flex gap-2">
                        <span className="font-mono text-xs font-bold text-brass">0{i + 1}</span>
                        <span>{h}</span>
                      </li>
                    ))}
                  </ul>
                </article>
              ))}
            </section>
          )}

          {/* Editorial Ball-by-Ball Commentary Feed */}
          <section className={`sheet-card rounded p-5 ${showSection('feed')}`} aria-label="Ball by ball feed">
            <div className="mb-3 flex items-center justify-between border-b border-rule pb-2">
              <h2 className="font-display text-xl font-bold uppercase tracking-wide text-pitch">
                Ball-by-Ball Desk
              </h2>
              <span className="font-mono text-[11px] text-ink-muted">Latest first</span>
            </div>
            {balls.length === 0 ? (
              <p className="py-6 text-center text-sm text-ink-soft">Deliveries will stream in here live.</p>
            ) : (
              <ol className="divide-y divide-rule/80">
                {[...balls].reverse().slice(0, 14).map((ball) => (
                  <li
                    key={`feed-${ball.seq}`}
                    className={`flex items-start gap-3 py-3 ${ball.wicket ? 'bg-leather-tint/50 -mx-5 px-5' : ''}`}
                  >
                    <div className="flex w-12 shrink-0 flex-col items-center">
                      <span className="font-mono text-xs font-bold text-pitch tabular">
                        {ball.overNumber}.{ball.ballNumber}
                      </span>
                      <span className="mt-1 font-mono text-[10px] text-ink-soft tabular">#{ball.seq}</span>
                    </div>
                    <div className="min-w-0 flex-1">
                      <div className="flex flex-wrap items-center gap-2">
                        <span
                          className={`rounded px-1.5 py-0.5 font-mono text-[10px] font-bold uppercase ${
                            ball.wicket
                              ? 'bg-crimson text-chalk'
                              : ball.runs === 6
                                ? 'bg-brass text-pitch'
                                : ball.runs === 4
                                  ? 'bg-turf text-chalk'
                                  : 'bg-paper-deep text-pitch'
                          }`}
                        >
                          {ball.wicket
                            ? 'WICKET'
                            : ball.extraType && ball.extraType !== 'NONE'
                              ? `${ball.extraType.replace('_', ' ')} +${ball.totalRuns}`
                              : ball.runs === 0
                                ? 'DOT'
                                : `${ball.runs} RUN${ball.runs === 1 ? '' : 'S'}`}
                        </span>
                        {(ball.bowlerName || ball.batterName) && (
                          <span className="text-xs font-semibold text-pitch">
                            {ball.bowlerName} to {ball.batterName}
                          </span>
                        )}
                      </div>
                      {ball.commentary && (
                        <p className="mt-1 text-sm leading-relaxed text-ink-muted">{ball.commentary}</p>
                      )}
                    </div>
                  </li>
                ))}
              </ol>
            )}
          </section>
        </div>

        {/* RIGHT COLUMN: Ask AI, Over Prediction Ticket + Leaderboard, Stand Chat */}
        <div className="space-y-5">
          {/* Ask The Match (with Voice Bonus) */}
          <section className={`sheet-card rounded overflow-hidden ${showSection('ask')}`} aria-label="Ask the Match AI">
            <div className="flex items-center justify-between border-b border-rule bg-pitch px-5 py-3 text-chalk">
              <h2 className="inline-flex items-center gap-2 font-display text-xl font-bold uppercase tracking-wide">
                <Sparkles className="h-4 w-4 text-brass" aria-hidden="true" />
                Ask The Match
              </h2>
              <span className="font-mono text-[10px] uppercase tracking-widest text-chalk/70">Grounded AI</span>
            </div>

            <div className="p-5">
              <div className="mb-3 flex flex-wrap gap-1.5">
                {['Who is the top scorer?', 'Most wickets?', 'Current run rate?', 'How many sixes?'].map(
                  (preset) => (
                    <button
                      key={preset}
                      type="button"
                      onClick={() => {
                        setQuestion(preset);
                        void submitAsk(preset);
                      }}
                      className="cursor-pointer rounded-full border border-rule-strong bg-paper px-2.5 py-1 text-[11px] font-semibold text-ink-muted transition hover:border-pitch hover:text-pitch"
                    >
                      {preset}
                    </button>
                  )
                )}
              </div>

              <form className="flex gap-2" onSubmit={handleAskSubmit}>
                <label className="sr-only" htmlFor="match-question">
                  Ask a question about the match
                </label>
                <input
                  id="match-question"
                  value={question}
                  onChange={(e) => setQuestion(e.target.value)}
                  maxLength={300}
                  placeholder="Ask from stored match stats..."
                  className="min-w-0 flex-1 rounded border border-rule-strong bg-white px-3 py-2 text-sm text-ink placeholder:text-ink-soft focus:border-turf focus:outline-none"
                />
                {speechSupported && (
                  <button
                    type="button"
                    onClick={toggleVoiceInput}
                    className={`inline-flex cursor-pointer items-center justify-center rounded border px-2.5 transition ${
                      listening
                        ? 'border-crimson bg-crimson text-chalk animate-pulse'
                        : 'border-rule-strong bg-paper text-pitch hover:border-pitch'
                    }`}
                    aria-label={listening ? 'Stop voice input' : 'Ask with voice'}
                    title={listening ? 'Listening...' : 'Voice Ask'}
                  >
                    {listening ? <MicOff className="h-4 w-4" aria-hidden="true" /> : <Mic className="h-4 w-4" aria-hidden="true" />}
                  </button>
                )}
                <button
                  type="submit"
                  disabled={asking || !question.trim()}
                  className="inline-flex cursor-pointer items-center gap-1.5 rounded bg-pitch px-3.5 py-2 text-xs font-bold uppercase tracking-wider text-chalk transition hover:bg-pitch-soft disabled:cursor-not-allowed disabled:opacity-50"
                >
                  <Send className="h-3.5 w-3.5" aria-hidden="true" />
                  {asking ? '...' : 'Ask'}
                </button>
              </form>

              {answer && (
                <div
                  className="mt-3 rounded border-l-4 border-turf bg-turf-tint/60 p-3 text-sm leading-relaxed text-pitch"
                  aria-live="polite"
                >
                  {answer}
                </div>
              )}
              {askError && (
                <p className="mt-3 text-xs font-semibold text-crimson" role="alert">
                  {askError}
                </p>
              )}
            </div>
          </section>

          {/* Perforated Over Prediction Ticket + Leaderboard */}
          <section className={`sheet-card ticket-edge rounded p-5 ${showSection('predict')}`} aria-label="Over predictions and leaderboard">
            <div className="flex items-center justify-between">
              <h2 className="inline-flex items-center gap-2 font-display text-xl font-bold uppercase tracking-wide text-pitch">
                <Trophy className="h-4 w-4 text-brass" aria-hidden="true" />
                Over Prediction Slip
              </h2>
              <span className="rounded bg-brass-soft px-2 py-0.5 font-mono text-[10px] font-bold uppercase text-pitch">
                10 / 3 pts
              </span>
            </div>

            <p className="mt-1.5 text-xs text-ink-muted">
              {predictionsClosedForInnings
                ? 'Waiting for next innings to open new predictions.'
                : `Predict runs in Innings ${match?.currentInnings ?? 1}, Over ${targetOver}. Locks on the first delivery.`}
            </p>

            <form className="mt-3 grid grid-cols-3 gap-2" onSubmit={(e) => void submitPrediction(e)}>
              {(['0-5', '6-10', '11+'] as const).map((bucket) => (
                <button
                  key={bucket}
                  type="button"
                  disabled={predictionsClosedForInnings}
                  aria-pressed={predictionBucket === bucket}
                  onClick={() => setPredictionBucket(bucket)}
                  className={`cursor-pointer rounded border-2 py-2.5 text-center font-display text-lg font-extrabold uppercase tracking-wide transition disabled:cursor-not-allowed disabled:opacity-40 ${
                    predictionBucket === bucket
                      ? 'border-turf bg-turf text-chalk'
                      : 'border-rule-strong bg-paper text-pitch hover:border-pitch'
                  }`}
                >
                  {bucket}
                </button>
              ))}
              <button
                type="submit"
                disabled={!predictionBucket || submittingPrediction || predictionsClosedForInnings}
                className="col-span-3 mt-1 cursor-pointer rounded bg-pitch py-2 text-xs font-bold uppercase tracking-wider text-chalk transition hover:bg-pitch-soft disabled:cursor-not-allowed disabled:opacity-45"
              >
                {submittingPrediction ? 'Locking Ticket...' : `Lock Prediction · Over ${targetOver}`}
              </button>
            </form>

            {predictionMessage && (
              <p className="mt-2.5 text-xs font-semibold text-turf" aria-live="polite">
                {predictionMessage}
              </p>
            )}
            {predictionError && (
              <p className="mt-2.5 text-xs font-semibold text-crimson" role="alert">
                {predictionError}
              </p>
            )}

            {myPredictions.length > 0 && (
              <div className="seam-divider mt-4 pt-3">
                <h3 className="font-mono text-[10px] font-bold uppercase tracking-widest text-ink-muted">
                  Your Tickets
                </h3>
                <div className="mt-2 flex flex-wrap gap-1.5">
                  {myPredictions.slice(0, 6).map((p, idx) => (
                    <span
                      key={p.id ?? idx}
                      className={`rounded border px-2 py-0.5 font-mono text-[10px] font-semibold tabular ${
                        p.status === 'SCORED'
                          ? 'border-turf/40 bg-turf-tint text-pitch'
                          : 'border-brass/50 bg-brass-soft text-pitch'
                      }`}
                    >
                      I{p.innings}·O{p.overNumber ?? p.over} [{p.bucket}]{' '}
                      {p.status === 'SCORED' ? `+${p.points ?? 0}` : 'WAIT'}
                    </span>
                  ))}
                </div>
              </div>
            )}

            <div className="seam-divider mt-4 pt-4">
              <h3 className="font-mono text-[11px] font-bold uppercase tracking-widest text-ink-muted">
                Leaderboard
              </h3>
              {leaderboardError && (
                <p className="mt-2 text-xs text-crimson" role="alert">{leaderboardError}</p>
              )}
              {leaderboard.length === 0 && !leaderboardError ? (
                <p className="mt-2 text-sm text-ink-soft">No predictions scored yet. Call the next over!</p>
              ) : (
                <ol className="mt-2 divide-y divide-rule/70">
                  {leaderboard.slice(0, 6).map((entry) => (
                    <li key={entry.userId ?? entry.rank} className="flex items-center justify-between py-2 text-sm">
                      <span className="flex items-center gap-2 text-pitch">
                        <span
                          className={`flex h-5 w-5 items-center justify-center rounded-full font-mono text-[10px] font-bold ${
                            entry.rank === 1
                              ? 'bg-brass text-pitch'
                              : 'bg-paper-deep text-ink-muted'
                          }`}
                        >
                          {entry.rank}
                        </span>
                        <span className="font-semibold">{entry.name}</span>
                      </span>
                      <span className="font-mono text-xs font-bold text-turf tabular">
                        {entry.points} pts
                      </span>
                    </li>
                  ))}
                </ol>
              )}
            </div>
          </section>

          {/* Fan Stand Chat */}
          <section className={`sheet-card rounded overflow-hidden ${showSection('chat')}`} aria-label="Fan chat">
            <div className="flex items-center justify-between border-b border-rule bg-paper-deep px-5 py-2.5">
              <h2 className="inline-flex items-center gap-2 font-display text-xl font-bold uppercase tracking-wide text-pitch">
                <MessageSquare className="h-4 w-4 text-crimson" aria-hidden="true" />
                The Stand Chat
              </h2>
              <span className="font-mono text-[10px] text-ink-muted">5 / 10s · AI Mod</span>
            </div>

            <div className="p-4">
              <div
                className="max-h-64 min-h-28 space-y-2.5 overflow-y-auto pr-1"
                aria-live="polite"
                aria-relevant="additions"
              >
                {chatStatus === 'loading' && <p className="text-sm text-ink-soft">Opening stand chat...</p>}
                {chatStatus === 'error' && chatMessages.length === 0 && (
                  <p className="text-xs font-semibold text-crimson" role="alert">{chatError}</p>
                )}
                {chatStatus === 'ready' && chatMessages.length === 0 && (
                  <p className="py-6 text-center text-sm text-ink-soft">
                    No banter yet. Start the chant!
                  </p>
                )}
                {chatMessages.map((msg) => (
                  <div
                    key={msg.id}
                    className={`rounded border px-3 py-2 text-sm ${
                      msg.userId === user?.id
                        ? 'border-turf/30 bg-turf-tint/55'
                        : 'border-rule bg-paper/60'
                    }`}
                  >
                    <div className="flex items-baseline justify-between gap-2">
                      <span className="text-xs font-bold text-pitch">
                        {msg.userName ?? msg.senderName ?? 'Fan'}
                      </span>
                      <span className="font-mono text-[10px] text-ink-soft tabular">
                        {formatShortTime(msg.createdAt)}
                      </span>
                    </div>
                    <p className="mt-0.5 break-words text-ink-muted">{msg.text}</p>
                  </div>
                ))}
                <div ref={chatEndRef} />
              </div>

              <form className="mt-3 flex gap-2" onSubmit={(e) => void sendChat(e)}>
                <label className="sr-only" htmlFor="fan-chat-message">Chat message</label>
                <input
                  id="fan-chat-message"
                  value={chatText}
                  onChange={(e) => setChatText(e.target.value)}
                  maxLength={500}
                  placeholder="Share your call..."
                  className="min-w-0 flex-1 rounded border border-rule-strong bg-white px-3 py-2 text-sm text-ink placeholder:text-ink-soft focus:border-turf focus:outline-none"
                />
                <button
                  type="submit"
                  disabled={!chatText.trim() || sendingChat}
                  className="inline-flex cursor-pointer items-center gap-1.5 rounded bg-crimson px-3.5 py-2 text-xs font-bold uppercase tracking-wider text-chalk transition hover:bg-crimson-deep disabled:cursor-not-allowed disabled:opacity-50"
                >
                  <Send className="h-3.5 w-3.5" aria-hidden="true" />
                  Send
                </button>
              </form>
              {chatError && chatStatus !== 'error' && (
                <p className="mt-2 text-xs font-semibold text-crimson" role="alert">{chatError}</p>
              )}
            </div>
          </section>
        </div>
      </div>

      {/* Mobile-First Sticky Bottom Dock */}
      <nav
        aria-label="Match centre sections"
        className="fixed bottom-0 left-0 right-0 z-30 grid grid-cols-5 border-t-2 border-brass bg-pitch text-chalk lg:hidden"
      >
        {(
          [
            { id: 'score', label: 'Score', icon: ClipboardList },
            { id: 'feed', label: 'Feed', icon: Zap },
            { id: 'predict', label: 'Predict', icon: Trophy },
            { id: 'chat', label: 'Chat', icon: MessageSquare },
            { id: 'ask', label: 'Ask AI', icon: Sparkles },
          ] as const
        ).map(({ id, label, icon: Icon }) => (
          <button
            key={id}
            type="button"
            onClick={() => setMobileTab(id)}
            aria-current={mobileTab === id ? 'page' : undefined}
            className={`flex cursor-pointer flex-col items-center gap-0.5 py-2.5 text-[10px] font-bold uppercase tracking-wider transition ${
              mobileTab === id ? 'bg-pitch-soft text-brass' : 'text-chalk/70 hover:text-chalk'
            }`}
          >
            <Icon className="h-4 w-4" aria-hidden="true" />
            {label}
          </button>
        ))}
      </nav>
    </main>
  );
}
