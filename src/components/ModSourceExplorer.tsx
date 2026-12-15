import { Check, Copy, Download, FileCode2, FileImage, FileText } from 'lucide-react';
import { useEffect, useState } from 'react';

export interface ModManifestEntry {
  path: string;
  fetchPath?: string;
  size: number;
  binary: boolean;
}

interface ModSourceExplorerProps {
  manifest: ModManifestEntry[];
}

export function ModSourceExplorer({ manifest }: ModSourceExplorerProps) {
  const [selectedPath, setSelectedPath] = useState<string>('');
  const [content, setContent] = useState<string>('');
  const [loading, setLoading] = useState(false);
  const [copied, setCopied] = useState(false);

  const selectedEntry = manifest.find((m) => m.path === selectedPath);

  useEffect(() => {
    if (!selectedPath && manifest.length > 0) {
      const preferred =
        manifest.find((m) => m.path.endsWith('CapeTextureConverter.java')) ??
        manifest.find((m) => !m.binary) ??
        manifest[0];
      setSelectedPath(preferred.path);
    }
  }, [manifest, selectedPath]);

  useEffect(() => {
    if (!selectedEntry || selectedEntry.binary) {
      setContent('');
      return;
    }
    let cancelled = false;
    setLoading(true);
    fetch(`/scape-mod/${selectedEntry.fetchPath ?? selectedEntry.path}`)
      .then((r) => r.text())
      .then((text) => {
        if (!cancelled) {
          setContent(text);
          setLoading(false);
        }
      })
      .catch(() => {
        if (!cancelled) {
          setContent('Unable to load file preview.');
          setLoading(false);
        }
      });
    return () => {
      cancelled = true;
    };
  }, [selectedEntry]);

  const handleCopy = async () => {
    if (!content) return;
    await navigator.clipboard.writeText(content);
    setCopied(true);
    setTimeout(() => setCopied(false), 1500);
  };

  const handleDownloadFile = async () => {
    if (!selectedEntry) return;
    const response = await fetch(`/scape-mod/${selectedEntry.fetchPath ?? selectedEntry.path}`);
    if (!response.ok) return;
    const blob = await response.blob();
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = selectedEntry.path.split('/').pop() ?? 'file';
    a.click();
    URL.revokeObjectURL(url);
  };

  return (
    <div className="grid grid-cols-1 lg:grid-cols-12 rounded-xl border border-slate-800 bg-[#111827] overflow-hidden">
      <div className="lg:col-span-4 border-b lg:border-b-0 lg:border-r border-slate-800 bg-[#0d131f] p-3">
        <div className="mb-2 flex items-center justify-between px-2">
          <span className="text-xs font-semibold text-slate-300">Repository Files</span>
          <span className="font-mono text-xs text-slate-500 tabular-nums">{manifest.length} files</span>
        </div>
        <div className="max-h-[420px] space-y-0.5 overflow-y-auto pr-1">
          {manifest.map((item) => {
            const active = item.path === selectedPath;
            return (
              <button
                key={item.path}
                type="button"
                onClick={() => setSelectedPath(item.path)}
                className={`flex w-full items-center justify-between gap-2 rounded-lg px-2.5 py-2 text-left text-xs transition-colors cursor-pointer ${
                  active
                    ? 'bg-slate-800 text-amber-300 font-medium'
                    : 'text-slate-400 hover:bg-slate-800/50 hover:text-slate-200'
                }`}
              >
                <span className="flex items-center gap-2 min-w-0">
                  {item.binary ? (
                    <FileImage className="h-3.5 w-3.5 shrink-0 text-slate-500" />
                  ) : item.path.endsWith('.java') ? (
                    <FileCode2 className="h-3.5 w-3.5 shrink-0 text-amber-400/80" />
                  ) : (
                    <FileText className="h-3.5 w-3.5 shrink-0 text-slate-500" />
                  )}
                  <span className="truncate font-mono">{item.path}</span>
                </span>
                <span className="shrink-0 font-mono text-[11px] text-slate-500 tabular-nums">
                  {item.size >= 1024 ? `${(item.size / 1024).toFixed(1)}K` : `${item.size}B`}
                </span>
              </button>
            );
          })}
        </div>
      </div>

      <div className="lg:col-span-8 flex flex-col bg-[#090d15]">
        <div className="flex items-center justify-between gap-3 border-b border-slate-800 px-4 py-2.5">
          <span className="truncate font-mono text-xs text-slate-300">{selectedPath || 'Select a file'}</span>
          {selectedEntry && (
            <div className="flex items-center gap-2 shrink-0">
              {!selectedEntry.binary && (
                <button
                  type="button"
                  onClick={handleCopy}
                  className="inline-flex items-center gap-1.5 rounded-md border border-slate-700 bg-slate-800/80 px-2.5 py-1 text-xs text-slate-200 hover:bg-slate-700 whitespace-nowrap shrink-0 cursor-pointer"
                >
                  {copied ? <Check className="h-3.5 w-3.5 text-emerald-400" /> : <Copy className="h-3.5 w-3.5" />}
                  {copied ? 'Copied' : 'Copy'}
                </button>
              )}
              <button
                type="button"
                onClick={handleDownloadFile}
                className="inline-flex items-center gap-1.5 rounded-md border border-slate-700 bg-slate-800/80 px-2.5 py-1 text-xs text-slate-200 hover:bg-slate-700 whitespace-nowrap shrink-0 cursor-pointer"
              >
                <Download className="h-3.5 w-3.5" />
                Download
              </button>
            </div>
          )}
        </div>

        <div className="flex-1 max-h-[420px] overflow-auto p-4">
          {!selectedEntry ? null : selectedEntry.binary ? (
            <div className="flex h-full min-h-[260px] flex-col items-center justify-center gap-3">
              <img
                src={`/scape-mod/${selectedEntry.fetchPath ?? selectedEntry.path}`}
                alt={selectedEntry.path}
                referrerPolicy="no-referrer"
                className="pixelated max-h-56 max-w-full rounded border border-slate-800 bg-[linear-gradient(45deg,#111827_25%,transparent_25%),linear-gradient(-45deg,#111827_25%,transparent_25%),linear-gradient(45deg,transparent_75%,#111827_75%),linear-gradient(-45deg,transparent_75%,#111827_75%)] bg-[length:16px_16px] bg-[position:0_0,0_8px,8px_-8px,-8px_0] p-2"
              />
              <span className="font-mono text-xs text-slate-400">
                {selectedEntry.path} · {selectedEntry.size.toLocaleString()} bytes
              </span>
            </div>
          ) : loading ? (
            <p className="text-xs text-slate-500">Loading source...</p>
          ) : (
            <pre className="font-mono text-xs leading-relaxed text-slate-200 whitespace-pre">
              <code>{content}</code>
            </pre>
          )}
        </div>
      </div>
    </div>
  );
}
