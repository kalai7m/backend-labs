import { useEffect, useMemo, useRef, useState } from 'react';
import mermaid from 'mermaid';

type SampleFile = { label: string; type: string };
type DashboardMetrics = {
  heapUsed: number;
  heapCommitted: number;
  threadCount: number;
  gcCount: number;
  gcTime: number;
  recentLogs: DownloadLog[];
};
type DownloadLog = {
  timestamp: string;
  requestId: string;
  method: string;
  requestedBytes: number;
  durationMillis: number;
  throughputMbps: number;
  heapUsedBefore: number;
  heapUsedAfter: number;
  heapDelta: number;
  threadCount: number;
  gcCountDelta: number;
  gcTimeDelta: number;
  notes: string;
  extra: Record<string, unknown>;
};
type BenchmarkSample = {
  method: string;
  label: string;
  fileSizeBytes: number;
  responseTimeMillis: number;
  throughputMbps: number;
  heapUsageBytes: number;
  threadCount: number;
  gcCountDelta: number;
  scalability: string;
  summary: string;
};
type Approach = {
  method: string;
  title: string;
  requestFlow: string;
  threadModel: string;
  memoryUsage: string;
  buffering: string;
  backpressure: string;
  blocking: string;
  advantages: string[];
  disadvantages: string[];
  useCases: string[];
};

type DownloadResult = {
  methodKey: string;
  label: string;
  durationMs: number;
  throughputMbps: number;
  downloadedBytes: number;
  memoryBefore?: DashboardMetrics;
  memoryAfter?: DashboardMetrics;
};

const methodConfig = [
  { key: 'byte-array', label: 'ResponseEntity<byte[]>', endpoint: '/api/downloads/sample/byte-array' },
  { key: 'streaming-response', label: 'StreamingResponseBody', endpoint: '/api/downloads/sample/streaming-response' },
  { key: 'input-stream-resource', label: 'InputStreamResource', endpoint: '/api/downloads/sample/input-stream-resource' }
];

mermaid.initialize({ startOnLoad: false, theme: 'neutral' });

function formatBytes(bytes: number) {
  if (bytes >= 1024 ** 3) return `${(bytes / 1024 ** 3).toFixed(2)} GB`;
  if (bytes >= 1024 ** 2) return `${(bytes / 1024 ** 2).toFixed(2)} MB`;
  if (bytes >= 1024) return `${(bytes / 1024).toFixed(2)} KB`;
  return `${bytes} B`;
}

function App() {
  const [sampleFiles, setSampleFiles] = useState<SampleFile[]>([]);
  const [selectedFileType, setSelectedFileType] = useState<string>('3mb-jpg');
  const [metrics, setMetrics] = useState<DashboardMetrics | null>(null);
  const [benchmarks, setBenchmarks] = useState<{ samples: BenchmarkSample[]; insights: string[]; chartDefinitions: Record<string, string> } | null>(null);
  const [approaches, setApproaches] = useState<Approach[]>([]);
  const [diagrams, setDiagrams] = useState<Record<string, string>>({});
  const [results, setResults] = useState<DownloadResult[]>([]);
  const [loading, setLoading] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [isFileMenuOpen, setIsFileMenuOpen] = useState(false);
  const fileMenuRef = useRef<HTMLDivElement | null>(null);

  useEffect(() => {
    void loadDashboard();
    const interval = window.setInterval(() => {
      void refreshMetrics();
    }, 2500);
    return () => window.clearInterval(interval);
  }, []);

  useEffect(() => {
    const render = async () => {
      for (const [key, diagram] of Object.entries(diagrams)) {
        const target = document.getElementById(`mermaid-${key}`);
        if (!target) continue;
        const { svg } = await mermaid.render(`diagram-${key}`, diagram);
        target.innerHTML = svg;
      }
    };
    void render();
  }, [diagrams]);

  useEffect(() => {
    function handlePointerDown(event: MouseEvent) {
      if (!fileMenuRef.current?.contains(event.target as Node)) {
        setIsFileMenuOpen(false);
      }
    }

    document.addEventListener('mousedown', handlePointerDown);
    return () => document.removeEventListener('mousedown', handlePointerDown);
  }, []);

  async function loadDashboard() {
    setError(null);
    try {
      const [sizesResponse, metricsResponse, benchmarkResponse, approachesResponse, diagramsResponse] = await Promise.all([
        fetch('/api/dashboard/sample-sizes'),
        fetch('/api/dashboard/metrics'),
        fetch('/api/dashboard/benchmarks'),
        fetch('/api/dashboard/approaches'),
        fetch('/api/dashboard/diagrams')
      ]);
      const [sizesData, metricsData, benchmarkData, approachesData, diagramsData] = await Promise.all([
        sizesResponse.json(),
        metricsResponse.json(),
        benchmarkResponse.json(),
        approachesResponse.json(),
        diagramsResponse.json()
      ]);
      setSampleFiles(sizesData);
      setMetrics(metricsData);
      setBenchmarks(benchmarkData);
      setApproaches(approachesData);
      setDiagrams(diagramsData);
      if (sizesData.length > 0) {
        setSelectedFileType(current =>
          sizesData.some((file: SampleFile) => file.type === current) ? current : sizesData[0].type
        );
      }
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Failed to load dashboard data');
    }
  }

  async function refreshMetrics() {
    const response = await fetch('/api/dashboard/metrics');
    const data = await response.json();
    setMetrics(data);
  }

  function triggerDirectDownload(endpoint: string, methodKey: string) {
    const anchor = document.createElement('a');
    anchor.href = `${endpoint}?type=${selectedFileType}`;
    anchor.download = `${methodKey}-${selectedFileType}`;
    anchor.click();
  }

  async function triggerBlobDownload(endpoint: string, label: string, methodKey: string) {
    setLoading(methodKey);
    setError(null);
    const before = metrics ?? (await (await fetch('/api/dashboard/metrics')).json());
    const started = performance.now();
    try {
      const response = await fetch(`${endpoint}?type=${selectedFileType}`);
      if (!response.ok) {
        const body = await response.json();
        throw new Error(body.error ?? 'Download failed');
      }
      const blob = await response.blob();
      const durationMs = performance.now() - started;
      const throughputMbps = ((blob.size * 8) / 1_000_000) / (durationMs / 1000);
      const after = await (await fetch('/api/dashboard/metrics')).json();
      const url = URL.createObjectURL(blob);
      const anchor = document.createElement('a');
      anchor.href = url;
      anchor.download = response.headers.get('Content-Disposition')?.match(/filename="?([^";]+)"?/)?.[1] ?? `${methodKey}-${selectedFileType}`;
      anchor.click();
      URL.revokeObjectURL(url);
      setResults(current => [
        {
          methodKey,
          label,
          durationMs,
          throughputMbps,
          downloadedBytes: blob.size,
          memoryBefore: before,
          memoryAfter: after
        },
        ...current.filter(item => item.methodKey !== methodKey)
      ]);
      setMetrics(after);
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Download failed');
    } finally {
      setLoading(null);
    }
  }

  const comparisonRows = useMemo(() => methodConfig.map(method => {
    const result = results.find(item => item.methodKey === method.key);
    return {
      label: method.label,
      duration: result ? `${result.durationMs.toFixed(0)} ms` : '—',
      throughput: result ? `${result.throughputMbps.toFixed(2)} Mbps` : '—',
      size: result ? formatBytes(result.downloadedBytes) : '—',
      heapDelta: result?.memoryBefore && result?.memoryAfter
        ? formatBytes(result.memoryAfter.heapUsed - result.memoryBefore.heapUsed)
        : '—',
      threadDelta: result?.memoryBefore && result?.memoryAfter
        ? `${result.memoryAfter.threadCount - result.memoryBefore.threadCount}`
        : '—'
    };
  }), [results]);

  return (
    <div className="min-h-screen bg-slate-100 text-slate-900">
      <div className="mx-auto flex max-w-7xl flex-col gap-6 px-4 py-8 sm:px-6 lg:px-8 lg:py-10">
        <header className="rounded-3xl border border-slate-200 bg-white p-6 lg:p-8">
          <p className="mb-2 text-sm font-semibold uppercase tracking-[0.18em] text-blue-600">Java Meetup Demo</p>
          <h1 className="text-4xl font-bold tracking-tight text-slate-950 sm:text-5xl">
            Streaming Large File Downloads in Spring Boot
          </h1>
          <p className="mt-4 max-w-4xl text-base leading-7 text-slate-600 sm:text-lg">
            Compare heap-heavy buffering, servlet streaming, and reactive Flux&lt;DataBuffer&gt; pipelines side-by-side.
          </p>
        </header>

        {error ? (
          <div className="rounded-2xl border border-red-200 bg-red-50 px-4 py-3 text-sm font-medium text-red-800">
            {error}
          </div>
        ) : null}

        <section className="grid gap-6 xl:grid-cols-2">
          <article className="rounded-3xl border border-slate-200 bg-white p-6">
            <h2 className="text-2xl font-semibold text-slate-950">Live download lab</h2>
            <div ref={fileMenuRef} className="mt-5 text-sm font-semibold text-slate-700">
              <span className="mb-2 block">Sample file</span>
              <button
                type="button"
                onClick={() => setIsFileMenuOpen(current => !current)}
                className="flex w-full items-center justify-between rounded-xl border border-slate-300 bg-white px-4 py-3 text-left text-sm text-slate-900 outline-none transition focus:border-blue-500 focus:ring-2 focus:ring-blue-200"
              >
                <span>
                  {sampleFiles.find(file => file.type === selectedFileType)?.label ?? 'Select sample file'}
                </span>
                <span className="ml-3 text-slate-500">▾</span>
              </button>
              {isFileMenuOpen ? (
                <div className="relative">
                  <div className="absolute z-10 mt-2 max-h-64 w-full overflow-auto rounded-xl border border-slate-200 bg-white py-2">
                    {sampleFiles.map(file => (
                      <button
                        key={file.type}
                        type="button"
                        onClick={() => {
                          setSelectedFileType(file.type);
                          setIsFileMenuOpen(false);
                        }}
                        className={`block w-full px-4 py-3 text-left text-sm transition hover:bg-slate-100 ${file.type === selectedFileType ? 'bg-blue-50 font-semibold text-blue-700' : 'text-slate-700'}`}
                      >
                        {file.label}
                      </button>
                    ))}
                  </div>
                </div>
              ) : null}
            </div>
            <div className="mt-5 grid gap-4 md:grid-cols-2 xl:grid-cols-1 2xl:grid-cols-2">
              {methodConfig.map(method => (
                <div key={method.key} className="rounded-2xl border border-slate-200 bg-slate-50 p-4">
                  <strong className="block text-base text-slate-950">{method.label}</strong>
                  <div className="mt-4 grid gap-3">
                    <button
                      onClick={() => triggerDirectDownload(method.endpoint, method.key)}
                      disabled={loading !== null}
                      className="rounded-xl bg-blue-600 px-4 py-3 text-sm font-semibold text-white transition hover:bg-blue-700 disabled:cursor-not-allowed disabled:opacity-60"
                    >
                      Direct link click
                    </button>
                    <button
                      onClick={() => void triggerBlobDownload(method.endpoint, method.label, method.key)}
                      disabled={loading !== null}
                      className="rounded-xl bg-slate-700 px-4 py-3 text-sm font-semibold text-white transition hover:bg-slate-800 disabled:cursor-not-allowed disabled:opacity-60"
                    >
                      {loading === method.key ? 'Running blob click...' : 'Blob click'}
                    </button>
                  </div>
                </div>
              ))}
            </div>
            <p className="mt-4 text-sm leading-6 text-slate-500">
              Direct link click lets the browser handle the download natively. Blob click shows the fetch → blob → object URL approach separately.
            </p>
          </article>

          <article className="rounded-3xl border border-slate-200 bg-white p-6">
            <h2 className="text-2xl font-semibold text-slate-950">JVM state</h2>
            {metrics ? (
              <div className="mt-5 grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
                <div className="rounded-2xl border border-slate-200 bg-slate-50 p-4">
                  <span className="block text-sm text-slate-500">Heap used</span>
                  <strong className="mt-2 block text-lg text-slate-950">{formatBytes(metrics.heapUsed)}</strong>
                </div>
                <div className="rounded-2xl border border-slate-200 bg-slate-50 p-4">
                  <span className="block text-sm text-slate-500">Heap committed</span>
                  <strong className="mt-2 block text-lg text-slate-950">{formatBytes(metrics.heapCommitted)}</strong>
                </div>
                <div className="rounded-2xl border border-slate-200 bg-slate-50 p-4">
                  <span className="block text-sm text-slate-500">Active threads</span>
                  <strong className="mt-2 block text-lg text-slate-950">{metrics.threadCount}</strong>
                </div>
                <div className="rounded-2xl border border-slate-200 bg-slate-50 p-4">
                  <span className="block text-sm text-slate-500">GC count</span>
                  <strong className="mt-2 block text-lg text-slate-950">{metrics.gcCount}</strong>
                </div>
                <div className="rounded-2xl border border-slate-200 bg-slate-50 p-4">
                  <span className="block text-sm text-slate-500">GC time</span>
                  <strong className="mt-2 block text-lg text-slate-950">{metrics.gcTime} ms</strong>
                </div>
                <div className="rounded-2xl border border-slate-200 bg-slate-50 p-4">
                  <span className="block text-sm text-slate-500">Recent logs</span>
                  <strong className="mt-2 block text-lg text-slate-950">{metrics.recentLogs.length}</strong>
                </div>
              </div>
            ) : (
              <p className="mt-4 text-sm text-slate-500">Loading metrics…</p>
            )}
          </article>
        </section>

        <section className="rounded-3xl border border-slate-200 bg-white p-6">
          <h2 className="text-2xl font-semibold text-slate-950">Side-by-side comparison</h2>
          <div className="mt-5 overflow-x-auto">
            <table className="min-w-full divide-y divide-slate-200 text-sm">
              <thead className="bg-slate-50">
                <tr>
                  <th className="px-4 py-3 text-left font-semibold text-slate-600">Implementation</th>
                  <th className="px-4 py-3 text-left font-semibold text-slate-600">Duration</th>
                  <th className="px-4 py-3 text-left font-semibold text-slate-600">Throughput</th>
                  <th className="px-4 py-3 text-left font-semibold text-slate-600">Downloaded</th>
                  <th className="px-4 py-3 text-left font-semibold text-slate-600">Heap delta</th>
                  <th className="px-4 py-3 text-left font-semibold text-slate-600">Thread delta</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-200 bg-white">
                {comparisonRows.map(row => (
                  <tr key={row.label}>
                    <td className="px-4 py-3 font-medium text-slate-950">{row.label}</td>
                    <td className="px-4 py-3 text-slate-700">{row.duration}</td>
                    <td className="px-4 py-3 text-slate-700">{row.throughput}</td>
                    <td className="px-4 py-3 text-slate-700">{row.size}</td>
                    <td className="px-4 py-3 text-slate-700">{row.heapDelta}</td>
                    <td className="px-4 py-3 text-slate-700">{row.threadDelta}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>

        <section className="grid gap-6 xl:grid-cols-2">
          <article className="rounded-3xl border border-slate-200 bg-white p-6">
            <h2 className="text-2xl font-semibold text-slate-950">Architecture diagrams</h2>
            <div className="mt-5 grid gap-5">
              <div>
                <h3 className="text-lg font-semibold text-slate-900">ResponseEntity&lt;byte[]&gt;</h3>
                <div id="mermaid-responseEntity" className="mt-3 overflow-auto rounded-2xl border border-slate-200 bg-slate-50 p-3" />
              </div>
              <div>
                <h3 className="text-lg font-semibold text-slate-900">StreamingResponseBody</h3>
                <div id="mermaid-streamingResponseBody" className="mt-3 overflow-auto rounded-2xl border border-slate-200 bg-slate-50 p-3" />
              </div>
              <div>
                <h3 className="text-lg font-semibold text-slate-900">Flux&lt;DataBuffer&gt;</h3>
                <div id="mermaid-fluxDataBuffer" className="mt-3 overflow-auto rounded-2xl border border-slate-200 bg-slate-50 p-3" />
              </div>
            </div>
          </article>

          <article className="rounded-3xl border border-slate-200 bg-white p-6">
            <h2 className="text-2xl font-semibold text-slate-950">Implementation guide</h2>
            <div className="mt-5 grid gap-4">
              {approaches.map(approach => (
                <div key={approach.title} className="rounded-2xl border border-slate-200 bg-slate-50 p-4">
                  <h3 className="text-lg font-semibold text-slate-950">{approach.title}</h3>
                  <div className="mt-3 space-y-2 text-sm leading-6 text-slate-700">
                    <p><strong className="text-slate-950">Request flow:</strong> {approach.requestFlow}</p>
                    <p><strong className="text-slate-950">Thread model:</strong> {approach.threadModel}</p>
                    <p><strong className="text-slate-950">Memory:</strong> {approach.memoryUsage}</p>
                    <p><strong className="text-slate-950">Buffering:</strong> {approach.buffering}</p>
                    <p><strong className="text-slate-950">Backpressure:</strong> {approach.backpressure}</p>
                    <p><strong className="text-slate-950">Blocking:</strong> {approach.blocking}</p>
                    <p><strong className="text-slate-950">Advantages:</strong> {approach.advantages.join(' · ')}</p>
                    <p><strong className="text-slate-950">Disadvantages:</strong> {approach.disadvantages.join(' · ')}</p>
                    <p><strong className="text-slate-950">Use cases:</strong> {approach.useCases.join(' · ')}</p>
                  </div>
                </div>
              ))}
            </div>
          </article>
        </section>

        <section className="grid gap-6 xl:grid-cols-2">
          <article className="rounded-3xl border border-slate-200 bg-white p-6">
            <h2 className="text-2xl font-semibold text-slate-950">Benchmark snapshots</h2>
            <div className="mt-5 grid gap-4">
              {benchmarks ? benchmarks.samples.map(sample => (
                <div key={`${sample.method}-${sample.label}`} className="rounded-2xl border border-slate-200 bg-slate-50 p-4">
                  <h3 className="text-lg font-semibold text-slate-950">{sample.method}</h3>
                  <p className="mt-1 text-sm text-slate-600">{sample.label}</p>
                  <div className="mt-4 grid gap-3 sm:grid-cols-2">
                    <span className="rounded-2xl border border-slate-200 bg-white p-4 text-sm text-slate-700">
                      Response time <strong className="block text-base text-slate-950">{sample.responseTimeMillis} ms</strong>
                    </span>
                    <span className="rounded-2xl border border-slate-200 bg-white p-4 text-sm text-slate-700">
                      Throughput <strong className="block text-base text-slate-950">{sample.throughputMbps.toFixed(1)} Mbps</strong>
                    </span>
                    <span className="rounded-2xl border border-slate-200 bg-white p-4 text-sm text-slate-700">
                      Heap <strong className="block text-base text-slate-950">{formatBytes(sample.heapUsageBytes)}</strong>
                    </span>
                    <span className="rounded-2xl border border-slate-200 bg-white p-4 text-sm text-slate-700">
                      Threads <strong className="block text-base text-slate-950">{sample.threadCount}</strong>
                    </span>
                    <span className="rounded-2xl border border-slate-200 bg-white p-4 text-sm text-slate-700">
                      GC delta <strong className="block text-base text-slate-950">{sample.gcCountDelta}</strong>
                    </span>
                    <span className="rounded-2xl border border-slate-200 bg-white p-4 text-sm text-slate-700">
                      Scalability <strong className="block text-base text-slate-950">{sample.scalability}</strong>
                    </span>
                  </div>
                  <p className="mt-4 text-sm leading-6 text-slate-700">{sample.summary}</p>
                </div>
              )) : <p className="text-sm text-slate-500">Loading benchmarks…</p>}
            </div>
          </article>

          <article className="rounded-3xl border border-slate-200 bg-white p-6">
            <h2 className="text-2xl font-semibold text-slate-950">What the charts should show</h2>
            {benchmarks ? (
              <ul className="mt-5 space-y-3 text-sm leading-6 text-slate-700">
                {Object.entries(benchmarks.chartDefinitions).map(([key, value]) => (
                  <li key={key} className="rounded-2xl border border-slate-200 bg-slate-50 p-4">
                    <strong className="text-slate-950">{key}:</strong> {value}
                  </li>
                ))}
              </ul>
            ) : null}
            <h3 className="mt-6 text-lg font-semibold text-slate-950">Key insights</h3>
            <ul className="mt-3 list-disc space-y-2 pl-5 text-sm leading-6 text-slate-700">
              {benchmarks?.insights.map(item => <li key={item}>{item}</li>)}
            </ul>
          </article>
        </section>

        <section className="rounded-3xl border border-slate-200 bg-white p-6">
          <h2 className="text-2xl font-semibold text-slate-950">Request log stream</h2>
          <div className="mt-5 grid gap-4">
            {metrics?.recentLogs.map(log => (
              <div key={log.requestId} className="rounded-2xl border border-slate-200 bg-slate-50 p-4">
                <div className="text-sm font-semibold text-slate-900">
                  {log.method} · {formatBytes(log.requestedBytes)} · {log.durationMillis} ms · {log.throughputMbps.toFixed(2)} Mbps
                </div>
                <div className="mt-2 text-sm text-slate-500">
                  Heap {formatBytes(log.heapUsedBefore)} → {formatBytes(log.heapUsedAfter)} | Threads {log.threadCount} | GC Δ {log.gcCountDelta}
                </div>
                <div className="mt-2 text-sm text-slate-500">{log.notes}</div>
              </div>
            ))}
          </div>
        </section>
      </div>
    </div>
  );
}

export default App;
