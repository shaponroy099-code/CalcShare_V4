/**
 * @license
 * SPDX-License-Identifier: Apache-2.0
 */

import React, { useState } from 'react';
import {
  Calculator,
  Cast,
  CheckCircle2,
  Copy,
  Delete,
  FolderGit2,
  History,
  Lock,
  Network,
  ShieldCheck,
  Smartphone,
  Terminal,
} from 'lucide-react';

type Tab = 'calculator' | 'android-project';

interface HistoryEntry {
  id: string;
  expression: string;
  result: string;
}

const ANDROID_PROJECT_MODULES = [
  {
    group: 'Gradle & GitHub Actions',
    files: [
      'settings.gradle.kts',
      'build.gradle.kts',
      'gradle/libs.versions.toml',
      'gradle/wrapper/gradle-wrapper.properties',
      'gradlew & gradlew.bat (Termux-safe POSIX)',
      'app/build.gradle.kts (SDK 26–35, Compose BOM)',
      '.github/workflows/build-apk.yml',
    ],
  },
  {
    group: 'Calculator Engine & Storage',
    files: [
      'com.shapon.calculator.calculator.CalculatorEngine.kt',
      'com.shapon.calculator.calculator.CalculatorController.kt',
      'com.shapon.calculator.data.AppPreferences.kt (Salted SHA-256 PIN)',
      'com.shapon.calculator.data.Models.kt',
    ],
  },
  {
    group: 'Local Networking & Hardware H.264 Streaming',
    files: [
      'com.shapon.calculator.network.NetworkMonitor.kt (WiFi + Hotspot)',
      'com.shapon.calculator.network.NsdDiscoveryManager.kt (_shaponcalc._tcp.)',
      'com.shapon.calculator.network.StreamProtocol.kt',
      'com.shapon.calculator.streaming.EncoderCapabilityChecker.kt',
      'com.shapon.calculator.streaming.ScreenStreamEncoder.kt',
      'com.shapon.calculator.streaming.ScreenStreamDecoder.kt',
      'com.shapon.calculator.streaming.ScreenShareManager.kt',
    ],
  },
  {
    group: 'Foreground Services',
    files: [
      'com.shapon.calculator.service.ScreenShareService.kt (mediaProjection)',
      'com.shapon.calculator.service.NetworkWaitingService.kt (connectedDevice)',
    ],
  },
  {
    group: '13 Jetpack Compose Screens',
    files: [
      'CalculatorHomeScreen.kt · CalculatorHistoryScreen.kt · ScientificCalculatorScreen.kt',
      'ScreenShareAccessScreen.kt · ScreenShareDashboardScreen.kt',
      'SenderSetupScreen.kt · ReceiverSetupScreen.kt · LiveScreenViewerScreen.kt',
      'VideoQualitySettingsScreen.kt · NetworkSettingsScreen.kt · NetworkInfoScreen.kt',
      'AppSettingsScreen.kt · AboutAppScreen.kt',
    ],
  },
];

function evaluatePreviewExpression(expr: string): string {
  try {
    const normalized = expr
      .replace(/×/g, '*')
      .replace(/÷/g, '/')
      .replace(/%/g, '/100');
    if (!/^[0-9+\-*/.() ]+$/.test(normalized)) return '';
    // Safe arithmetic parser via Function on strictly validated math chars
    const val = Function(`"use strict"; return (${normalized});`)();
    if (typeof val !== 'number' || !Number.isFinite(val)) return 'Error';
    return Number(val.toPrecision(12)).toString();
  } catch {
    return '';
  }
}

export default function App() {
  const [activeTab, setActiveTab] = useState<Tab>('calculator');
  const [expression, setExpression] = useState<string>('');
  const [history, setHistory] = useState<HistoryEntry[]>([]);
  const [showHistory, setShowHistory] = useState<boolean>(false);
  const [copiedText, setCopiedText] = useState<string | null>(null);

  const livePreview = expression ? evaluatePreviewExpression(expression) : '';

  const append = (val: string) => {
    setExpression((prev) => (prev === '0' && /[0-9]/.test(val) ? val : prev + val));
  };

  const handleOperator = (op: string) => {
    setExpression((prev) => {
      if (!prev) return op === '-' ? '-' : '';
      if (/[+\-×÷]$/.test(prev)) return prev.slice(0, -1) + op;
      return prev + op;
    });
  };

  const handleToggleSign = () => {
    setExpression((prev) => {
      if (!prev) return '-';
      if (prev.startsWith('-')) return prev.slice(1);
      return `-${prev}`;
    });
  };

  const handleEquals = () => {
    if (!expression) return;
    const res = evaluatePreviewExpression(expression);
    if (res && res !== 'Error') {
      setHistory((prev) => [
        { id: String(Date.now()), expression, result: res },
        ...prev.slice(0, 29),
      ]);
      setExpression(res);
    }
  };

  const copyText = (value: string) => {
    if (!value) return;
    navigator.clipboard?.writeText(value);
    setCopiedText(value);
    setTimeout(() => setCopiedText(null), 1500);
  };

  return (
    <div className="min-h-screen bg-black text-white flex flex-col">
      {/* Top Header */}
      <header className="border-b border-[#26262A] bg-black/95 px-4 py-3">
        <div className="max-w-5xl mx-auto flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-xl bg-[#151515] border border-[#4169FF]/50 flex items-center justify-center">
              <Calculator className="w-5 h-5 text-[#4169FF]" />
            </div>
            <div>
              <h1 className="text-base font-bold tracking-wide">CALCULATOR</h1>
              <p className="text-xs text-zinc-400">
                com.shapon.calculator · by SHAPON
              </p>
            </div>
          </div>

          <div className="flex items-center gap-2 bg-[#151515] p-1 rounded-xl border border-[#26262A]">
            <button
              onClick={() => setActiveTab('calculator')}
              className={`px-3 py-1.5 rounded-lg text-xs font-semibold transition ${
                activeTab === 'calculator'
                  ? 'bg-[#4169FF] text-white'
                  : 'text-zinc-400 hover:text-white'
              }`}
            >
              Offline Calculator UI
            </button>
            <button
              onClick={() => setActiveTab('android-project')}
              className={`px-3 py-1.5 rounded-lg text-xs font-semibold transition ${
                activeTab === 'android-project'
                  ? 'bg-[#4169FF] text-white'
                  : 'text-zinc-400 hover:text-white'
              }`}
            >
              Android Project & APK Build
            </button>
          </div>
        </div>
      </header>

      {activeTab === 'calculator' ? (
        <main className="flex-1 flex items-center justify-center p-4">
          <div className="w-full max-w-sm bg-black border border-[#26262A] rounded-[32px] p-5 shadow-2xl">
            {/* Phone Top Bar */}
            <div className="flex items-center justify-between mb-4">
              <div>
                <span className="text-xs font-bold tracking-widest text-white">CALCULATOR</span>
                <p className="text-[10px] text-zinc-500">Pure Dark Material 3 Preview</p>
              </div>
              <div className="flex items-center gap-1.5">
                <button
                  onClick={() => setShowHistory((v) => !v)}
                  className="p-2 rounded-full bg-[#151515] hover:bg-[#1D1D21] text-zinc-300"
                  title="History"
                >
                  <History className="w-4 h-4" />
                </button>
                <button
                  onClick={() => setActiveTab('android-project')}
                  className="p-2 rounded-full bg-[#141D3D] text-[#4169FF]"
                  title="Screen Share Android Project"
                >
                  <Cast className="w-4 h-4" />
                </button>
              </div>
            </div>

            {showHistory ? (
              <div className="h-[420px] overflow-y-auto space-y-2 pr-1">
                <div className="flex items-center justify-between mb-2">
                  <span className="text-xs font-semibold text-zinc-400">
                    Offline History ({history.length})
                  </span>
                  {history.length > 0 && (
                    <button
                      onClick={() => setHistory([])}
                      className="text-xs text-[#4169FF] font-semibold"
                    >
                      Clear
                    </button>
                  )}
                </div>
                {history.length === 0 ? (
                  <p className="text-sm text-zinc-500 text-center py-16">
                    No calculations yet
                  </p>
                ) : (
                  history.map((item) => (
                    <button
                      key={item.id}
                      onClick={() => {
                        setExpression(item.result);
                        setShowHistory(false);
                      }}
                      className="w-full text-left bg-[#151515] hover:bg-[#1D1D21] border border-[#26262A] rounded-2xl p-3"
                    >
                      <div className="text-xs text-zinc-400">{item.expression}</div>
                      <div className="text-lg font-semibold text-white">= {item.result}</div>
                    </button>
                  ))
                )}
              </div>
            ) : (
              <>
                {/* Display */}
                <div className="h-32 flex flex-col justify-end items-end pb-4">
                  <div className="text-4xl font-light tracking-tight text-white truncate max-w-full">
                    {expression || '0'}
                  </div>
                  <div className="flex items-center gap-2 mt-2 h-7">
                    {livePreview && livePreview !== expression && (
                      <>
                        <span className="text-lg text-zinc-400">= {livePreview}</span>
                        <button
                          onClick={() => copyText(livePreview)}
                          className="p-1.5 rounded-full bg-[#151515] text-[#4169FF]"
                          title="Copy result"
                        >
                          <Copy className="w-3.5 h-3.5" />
                        </button>
                      </>
                    )}
                    {copiedText && (
                      <span className="text-xs text-emerald-400">Copied</span>
                    )}
                  </div>
                </div>

                {/* Keypad */}
                <div className="grid grid-cols-4 gap-3">
                  <button
                    onClick={() => setExpression('')}
                    className="h-16 rounded-2xl bg-[#1D1D21] text-[#4169FF] font-semibold text-lg active:scale-95 transition"
                  >
                    AC
                  </button>
                  <button
                    onClick={() => setExpression((p) => p.slice(0, -1))}
                    className="h-16 rounded-2xl bg-[#1D1D21] text-white font-semibold flex items-center justify-center active:scale-95 transition"
                    aria-label="DEL"
                  >
                    <Delete className="w-5 h-5" />
                  </button>
                  <button
                    onClick={handleToggleSign}
                    className="h-16 rounded-2xl bg-[#1D1D21] text-white font-semibold text-lg active:scale-95 transition"
                  >
                    +/-
                  </button>
                  <button
                    onClick={() => handleOperator('÷')}
                    className="h-16 rounded-2xl bg-[#4169FF] text-white font-semibold text-2xl active:scale-95 transition"
                  >
                    ÷
                  </button>

                  {['7', '8', '9'].map((d) => (
                    <button
                      key={d}
                      onClick={() => append(d)}
                      className="h-16 rounded-2xl bg-[#151515] text-white font-medium text-2xl active:scale-95 transition"
                    >
                      {d}
                    </button>
                  ))}
                  <button
                    onClick={() => handleOperator('×')}
                    className="h-16 rounded-2xl bg-[#4169FF] text-white font-semibold text-2xl active:scale-95 transition"
                  >
                    ×
                  </button>

                  {['4', '5', '6'].map((d) => (
                    <button
                      key={d}
                      onClick={() => append(d)}
                      className="h-16 rounded-2xl bg-[#151515] text-white font-medium text-2xl active:scale-95 transition"
                    >
                      {d}
                    </button>
                  ))}
                  <button
                    onClick={() => handleOperator('-')}
                    className="h-16 rounded-2xl bg-[#4169FF] text-white font-semibold text-2xl active:scale-95 transition"
                  >
                    -
                  </button>

                  {['1', '2', '3'].map((d) => (
                    <button
                      key={d}
                      onClick={() => append(d)}
                      className="h-16 rounded-2xl bg-[#151515] text-white font-medium text-2xl active:scale-95 transition"
                    >
                      {d}
                    </button>
                  ))}
                  <button
                    onClick={() => handleOperator('+')}
                    className="h-16 rounded-2xl bg-[#4169FF] text-white font-semibold text-2xl active:scale-95 transition"
                  >
                    +
                  </button>

                  <button
                    onClick={() => append('%')}
                    className="h-16 rounded-2xl bg-[#151515] text-white font-medium text-xl active:scale-95 transition"
                  >
                    %
                  </button>
                  <button
                    onClick={() => append('0')}
                    className="h-16 rounded-2xl bg-[#151515] text-white font-medium text-2xl active:scale-95 transition"
                  >
                    0
                  </button>
                  <button
                    onClick={() => append('.')}
                    className="h-16 rounded-2xl bg-[#151515] text-white font-medium text-2xl active:scale-95 transition"
                  >
                    .
                  </button>
                  <button
                    onClick={handleEquals}
                    className="h-16 rounded-2xl bg-[#4169FF] text-white font-semibold text-2xl active:scale-95 transition"
                  >
                    =
                  </button>
                </div>
              </>
            )}
          </div>
        </main>
      ) : (
        <main className="flex-1 max-w-5xl w-full mx-auto p-6 space-y-6">
          <div className="bg-[#151515] border border-[#26262A] rounded-2xl p-5 flex flex-col sm:flex-row sm:items-center justify-between gap-4">
            <div>
              <div className="flex items-center gap-2 text-[#4169FF] text-xs font-semibold uppercase tracking-wider mb-1">
                <Smartphone className="w-4 h-4" /> Native Android Studio Project Generated
              </div>
              <h2 className="text-xl font-bold">
                CALCULATOR — Local WiFi Screen Share Pro
              </h2>
              <p className="text-sm text-zinc-400 mt-1">
                Complete Kotlin + Jetpack Compose + Material 3 source tree generated in the workspace root alongside GitHub Actions APK CI.
              </p>
            </div>
            <div className="text-xs bg-[#141D3D] border border-[#4169FF]/40 rounded-xl px-4 py-3 text-zinc-200 shrink-0">
              <div>Package: <span className="font-mono text-white">com.shapon.calculator</span></div>
              <div>SDK: <span className="text-white">Android 8.0+ (API 26–35)</span></div>
              <div>Default Stream: <span className="text-[#4169FF] font-semibold">720p · 30 FPS (Max 1080p · 60 FPS)</span></div>
            </div>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
            <div className="bg-[#151515] border border-[#26262A] rounded-2xl p-4">
              <ShieldCheck className="w-5 h-5 text-[#4169FF] mb-2" />
              <h3 className="font-semibold text-sm">Explicit Consent & PIN</h3>
              <p className="text-xs text-zinc-400 mt-1">
                Owner PIN gate, transparent screen share disclosure, fresh MediaProjection consent every session, and mandatory Sender approval before viewing.
              </p>
            </div>
            <div className="bg-[#151515] border border-[#26262A] rounded-2xl p-4">
              <Network className="w-5 h-5 text-[#4169FF] mb-2" />
              <h3 className="font-semibold text-sm">WiFi & Hotspot Only</h3>
              <p className="text-xs text-zinc-400 mt-1">
                Direct local TCP + hardware H.264 MediaCodec + NSD mDNS discovery. Detects WiFi, Android Hotspot, IP changes, and reconnects without cloud servers.
              </p>
            </div>
            <div className="bg-[#151515] border border-[#26262A] rounded-2xl p-4">
              <Lock className="w-5 h-5 text-[#4169FF] mb-2" />
              <h3 className="font-semibold text-sm">Separate Background Services</h3>
              <p className="text-xs text-zinc-400 mt-1">
                Dedicated NetworkWaitingService (15m–24h, Unlimited, Custom timer) separate from ScreenShareService, with persistent notifications & Stop buttons.
              </p>
            </div>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            {ANDROID_PROJECT_MODULES.map((mod) => (
              <div
                key={mod.group}
                className="bg-[#151515] border border-[#26262A] rounded-2xl p-4"
              >
                <div className="flex items-center gap-2 font-semibold text-sm mb-3">
                  <FolderGit2 className="w-4 h-4 text-[#4169FF]" />
                  <span>{mod.group}</span>
                </div>
                <ul className="space-y-1.5">
                  {mod.files.map((f) => (
                    <li key={f} className="text-xs text-zinc-300 flex items-start gap-2 font-mono">
                      <CheckCircle2 className="w-3.5 h-3.5 text-emerald-400 shrink-0 mt-0.5" />
                      <span>{f}</span>
                    </li>
                  ))}
                </ul>
              </div>
            ))}
          </div>

          <div className="bg-[#151515] border border-[#26262A] rounded-2xl p-5">
            <div className="flex items-center gap-2 font-semibold text-sm mb-2">
              <Terminal className="w-4 h-4 text-[#4169FF]" />
              <span>GitHub Actions APK Build (Termux-Compatible)</span>
            </div>
            <p className="text-xs text-zinc-400 mb-3">
              Push this project to GitHub (from Android Termux or Android Studio). <code className="text-white">.github/workflows/build-apk.yml</code> builds both Debug and Release APKs with JDK 17 & Gradle 8.9 and uploads them as downloadable artifacts.
            </p>
            <pre className="bg-black border border-[#26262A] rounded-xl p-3 text-xs text-zinc-200 overflow-x-auto">
{`git init
git add .
git commit -m "CALCULATOR Pro Android project"
git branch -M main
git remote add origin https://github.com/<username>/<repo>.git
git push -u origin main`}
            </pre>
          </div>
        </main>
      )}
    </div>
  );
}
