import JSZip from 'jszip';
import { Check, Copy, Download, Upload } from 'lucide-react';
import { DragEvent, useCallback, useEffect, useState } from 'react';
import { CapePreviewStage } from './components/CapePreviewStage';
import { MinecraftUiSimulator } from './components/MinecraftUiSimulator';
import { ModManifestEntry, ModSourceExplorer } from './components/ModSourceExplorer';
import { CapeConversionResult, convertCapeImageSource } from './utils/capeConverter';

const STARTER_CAPES = [
  { url: '/mod-assets/royal_crimson_labymod.png', name: 'royal_crimson_labymod.png' },
  { url: '/mod-assets/royal_crimson_skinmc.png', name: 'royal_crimson_skinmc.png' },
];

export default function App() {
  const [manifest, setManifest] = useState<ModManifestEntry[]>([]);
  const [capes, setCapes] = useState<CapeConversionResult[]>([]);
  const [selectedName, setSelectedName] = useState<string | null>(null);
  const [activeCapeName, setActiveCapeName] = useState<string | null>('royal_crimson_labymod.png');
  const [loadingCapes, setLoadingCapes] = useState(true);
  const [downloadingZip, setDownloadingZip] = useState(false);
  const [zipError, setZipError] = useState<string | null>(null);
  const [dragActive, setDragActive] = useState(false);
  const [buildYml, setBuildYml] = useState<string>('');
  const [copiedYml, setCopiedYml] = useState(false);

  useEffect(() => {
    let cancelled = false;

    async function bootstrap() {
      try {
        const [manifestRes, starterResults] = await Promise.all([
          fetch('/scape-mod-manifest.json').then((r) => r.json() as Promise<ModManifestEntry[]>),
          Promise.all(STARTER_CAPES.map((item) => convertCapeImageSource(item.url, item.name))),
        ]);
        if (!cancelled) {
          setManifest(manifestRes);
          setCapes(starterResults);
          setSelectedName(starterResults[0]?.name ?? null);
          setLoadingCapes(false);
          const ymlEntry = manifestRes.find((m) => m.path === '.github/workflows/build.yml');
          if (ymlEntry) {
            fetch(`/scape-mod/${ymlEntry.fetchPath ?? ymlEntry.path}`)
              .then((r) => (r.ok ? r.text() : ''))
              .then((txt) => {
                if (!cancelled && txt) setBuildYml(txt);
              })
              .catch(() => {});
          }
        }
      } catch {
        if (!cancelled) {
          setLoadingCapes(false);
        }
      }
    }

    bootstrap();
    return () => {
      cancelled = true;
    };
  }, []);

  const handleImportFile = useCallback(async (file: File) => {
    if (!file.name.toLowerCase().endsWith('.png')) return;
    const objectUrl = URL.createObjectURL(file);
    try {
      const result = await convertCapeImageSource(objectUrl, file.name);
      setCapes((prev) => {
        const filtered = prev.filter((c) => c.name !== result.name);
        return [result, ...filtered];
      });
      setSelectedName(result.name);
    } finally {
      URL.revokeObjectURL(objectUrl);
    }
  }, []);

  const handleRemoveCape = useCallback(
    (name: string) => {
      setCapes((prev) => {
        const next = prev.filter((c) => c.name !== name);
        if (selectedName === name) {
          setSelectedName(next[0]?.name ?? null);
        }
        return next;
      });
      if (activeCapeName === name) {
        setActiveCapeName(null);
      }
    },
    [activeCapeName, selectedName]
  );

  const handleDrop = useCallback(
    (e: DragEvent<HTMLDivElement>) => {
      e.preventDefault();
      setDragActive(false);
      const files = Array.from(e.dataTransfer.files);
      for (const file of files) {
        if (file.name.toLowerCase().endsWith('.png')) {
          void handleImportFile(file);
        }
      }
    },
    [handleImportFile]
  );

  const handleDownloadZip = useCallback(async () => {
    if (manifest.length === 0 || downloadingZip) return;
    setDownloadingZip(true);
    setZipError(null);
    try {
      const zip = new JSZip();
      await Promise.all(
        manifest.map(async (entry) => {
          const response = await fetch(`/scape-mod/${entry.fetchPath ?? entry.path}`);
          if (!response.ok) {
            throw new Error(`Failed to fetch ${entry.path}`);
          }
          const buffer = await response.arrayBuffer();
          zip.file(`scape-mod/${entry.path}`, buffer);
        })
      );
      const blob = await zip.generateAsync({ type: 'blob', compression: 'DEFLATE' });
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = 'scape-mod-26.2-github.zip';
      a.click();
      URL.revokeObjectURL(url);
    } catch (err) {
      setZipError(err instanceof Error ? err.message : 'Unable to package repository archive.');
    } finally {
      setDownloadingZip(false);
    }
  }, [downloadingZip, manifest]);

  const selectedCape = capes.find((c) => c.name === selectedName) ?? capes[0] ?? null;

  return (
    <div className="min-h-screen bg-[#0b0f17] text-slate-100">
      {/* Top Bar Contract: 3 zones separated by gap-8 */}
      <header className="sticky top-0 z-30 border-b border-slate-800/80 bg-[#0b0f17]/95 backdrop-blur">
        <div className="mx-auto flex max-w-6xl items-center justify-between gap-8 px-6 py-4">
          <a
            href="#top"
            className="text-lg font-bold tracking-tight text-white whitespace-nowrap shrink-0"
          >
            SCape Mod
          </a>

          <nav className="hidden md:flex items-center gap-6 text-sm font-medium text-slate-400">
            <a href="#tester" className="hover:text-white transition-colors whitespace-nowrap shrink-0">
              Cape Tester
            </a>
            <a href="#ui-preview" className="hover:text-white transition-colors whitespace-nowrap shrink-0">
              In-Game UI
            </a>
            <a href="#source" className="hover:text-white transition-colors whitespace-nowrap shrink-0">
              Source Files
            </a>
            <a href="#github-build" className="hover:text-white transition-colors whitespace-nowrap shrink-0">
              GitHub Build
            </a>
          </nav>

          <button
            type="button"
            onClick={handleDownloadZip}
            disabled={downloadingZip || manifest.length === 0}
            className="inline-flex items-center gap-2 rounded-lg bg-amber-500 px-4 py-2 text-xs font-semibold text-slate-950 hover:bg-amber-400 disabled:opacity-50 transition-colors whitespace-nowrap shrink-0 cursor-pointer"
          >
            <Download className="h-3.5 w-3.5" />
            {downloadingZip ? 'Packaging...' : 'Download Mod Repo (.zip)'}
          </button>
        </div>
      </header>

      <main id="top" className="mx-auto max-w-6xl px-6 py-10 space-y-14">
        {zipError && (
          <div className="rounded-lg border border-rose-800 bg-rose-950/60 px-4 py-3 text-xs text-rose-200">
            {zipError}
          </div>
        )}

        {/* Hero Section */}
        <section className="grid grid-cols-1 items-stretch gap-8 lg:grid-cols-12">
          <div className="lg:col-span-8 flex flex-col justify-between rounded-xl border border-slate-800 bg-[#111827] p-7">
            <div>
              <p className="text-xs text-slate-400">
                Minecraft 26.2 · Fabric 0.20.1 · Paper Plugin · SkinsRestorer Ready · Java 25
              </p>
              <h1 className="mt-3 max-w-2xl text-3xl sm:text-4xl font-bold tracking-tight text-white [text-wrap:balance]">
                Zero-Impact Capes for Fabric &amp; Paper with Auto LabyMod to Elytra
              </h1>
              <p className="mt-4 max-w-2xl text-sm leading-relaxed text-slate-300">
                SCape runs on both your client and Paper servers with O(1) skin caching, zero per-frame allocations,
                and full SkinsRestorer compatibility. Equip Original Minecraft, SkinMC, McSkins, or LabyMod (
                <span className="font-mono text-amber-300">22:17</span>) capes via the vanilla-styled button or{' '}
                <span className="font-mono text-amber-300">/scape add</span> &amp;{' '}
                <span className="font-mono text-amber-300">/scape capes</span>.
              </p>
            </div>

            <div className="mt-8 grid grid-cols-2 gap-4 border-t border-slate-800 pt-6 sm:grid-cols-4">
              <div>
                <div className="font-mono text-lg font-semibold text-white tabular-nums">0 alloc</div>
                <div className="text-xs text-slate-400">Per render frame</div>
              </div>
              <div>
                <div className="font-mono text-lg font-semibold text-white tabular-nums">26.2</div>
                <div className="text-xs text-slate-400">Fabric Loom 1.17+</div>
              </div>
              <div>
                <div className="font-mono text-lg font-semibold text-white tabular-nums">3 Formats</div>
                <div className="text-xs text-slate-400">Laby · SkinMC · Vanilla</div>
              </div>
              <div>
                <div className="font-mono text-lg font-semibold text-white tabular-nums">1 Texture</div>
                <div className="text-xs text-slate-400">GPU VRAM footprint</div>
              </div>
            </div>
          </div>

          <div className="lg:col-span-4 flex flex-col justify-between rounded-xl border border-slate-800 bg-[#111827] p-6">
            <div className="flex items-center justify-between gap-4">
              <div>
                <h2 className="text-sm font-semibold text-white">Mod Logo & Button Icon</h2>
                <p className="mt-0.5 text-xs text-slate-400">1:1 icon.png · Transparent UI button</p>
              </div>
              <div className="flex h-11 w-11 items-center justify-center rounded-lg border border-slate-700 bg-[#1a2234]">
                <img
                  src="/mod-assets/cape_icon.png"
                  alt="Transparent SCape button icon"
                  referrerPolicy="no-referrer"
                  className="pixelated h-8 w-8 object-contain"
                />
              </div>
            </div>

            <div className="mt-5 flex flex-1 items-center justify-center">
              <img
                src="/mod-assets/icon.png"
                alt="SCape Mod 1:1 Logo"
                referrerPolicy="no-referrer"
                className="aspect-square w-full max-w-[230px] rounded-xl border border-slate-800 object-cover"
              />
            </div>
          </div>
        </section>

        {/* Cape Converter & Tester */}
        <section id="tester" className="space-y-5">
          <div className="flex flex-wrap items-end justify-between gap-4">
            <div>
              <h2 className="text-2xl font-bold tracking-tight text-white">Cape Format Tester & Auto Elytra Converter</h2>
              <p className="mt-1 text-sm text-slate-400">
                Matches the mod&apos;s exact Java texture pipeline. LabyMod <span className="font-mono">352×272</span> capes
                auto-synthesize notched Elytra wings.
              </p>
            </div>
            <label className="inline-flex items-center gap-2 rounded-lg border border-slate-700 bg-slate-800 px-4 py-2 text-xs font-medium text-slate-100 hover:bg-slate-700 transition-colors cursor-pointer whitespace-nowrap shrink-0">
              <Upload className="h-3.5 w-3.5" />
              Test Custom PNG
              <input
                type="file"
                accept="image/png"
                className="hidden"
                onChange={(e) => {
                  const f = e.target.files?.[0];
                  if (f) void handleImportFile(f);
                  e.target.value = '';
                }}
              />
            </label>
          </div>

          <div
            onDragOver={(e) => {
              e.preventDefault();
              setDragActive(true);
            }}
            onDragLeave={() => setDragActive(false)}
            onDrop={handleDrop}
            className={`grid grid-cols-1 gap-6 lg:grid-cols-12 rounded-xl transition-colors ${
              dragActive ? 'ring-2 ring-amber-400 bg-amber-500/5' : ''
            }`}
          >
            <div className="lg:col-span-4 space-y-2 rounded-xl border border-slate-800 bg-[#111827] p-4">
              <div className="flex items-center justify-between px-1 pb-2 border-b border-slate-800">
                <span className="text-xs font-semibold text-slate-300">Loaded Capes</span>
                <span className="font-mono text-xs text-slate-500 tabular-nums">{capes.length} items</span>
              </div>

              <div className="space-y-2 pt-1">
                {capes.map((cape) => {
                  const isSel = selectedCape?.name === cape.name;
                  return (
                    <button
                      key={cape.name}
                      type="button"
                      onClick={() => setSelectedName(cape.name)}
                      className={`flex w-full items-center gap-3 rounded-lg border p-2.5 text-left transition-colors cursor-pointer ${
                        isSel
                          ? 'border-amber-500/70 bg-slate-800/90'
                          : 'border-slate-800 bg-[#0d131f] hover:border-slate-700'
                      }`}
                    >
                      <img
                        src={cape.capeFrontDataUrl}
                        alt={cape.name}
                        referrerPolicy="no-referrer"
                        className="pixelated h-12 w-[30px] shrink-0 rounded-sm border border-slate-700"
                      />
                      <div className="min-w-0 flex-1">
                        <div className="truncate text-xs font-semibold text-slate-100">{cape.name}</div>
                        <div className="mt-0.5 text-[11px] text-slate-400">{cape.formatLabel}</div>
                        <div className="mt-0.5 font-mono text-[11px] text-slate-500 tabular-nums">
                          {cape.sourceWidth}×{cape.sourceHeight} → {cape.outputWidth}×{cape.outputHeight}
                        </div>
                      </div>
                    </button>
                  );
                })}
              </div>

              <p className="pt-2 text-xs text-slate-500">
                Drag and drop any <span className="font-mono">.png</span> cape onto this panel to verify conversion.
              </p>
            </div>

            <div className="lg:col-span-8">
              <CapePreviewStage cape={selectedCape} loading={loadingCapes} />
            </div>
          </div>
        </section>

        {/* Interactive In-Game UI Simulator */}
        <section id="ui-preview" className="space-y-4">
          <div>
            <h2 className="text-2xl font-bold tracking-tight text-white">In-Game Button & Cape Manager Flow</h2>
            <p className="mt-1 text-sm text-slate-400">
              Black background removed from the Title Screen button icon. Clicking the icon on the Title Screen, Pause Menu, or Skin Screen opens SCape Manager.
            </p>
          </div>
          <MinecraftUiSimulator
            capes={capes}
            activeCapeName={activeCapeName}
            onEquip={setActiveCapeName}
            onRemove={handleRemoveCape}
            onUploadFile={(file) => void handleImportFile(file)}
          />
        </section>

        {/* Source Explorer */}
        <section id="source" className="space-y-4">
          <div>
            <h2 className="text-2xl font-bold tracking-tight text-white">Fabric 26.2 Mod Source Code</h2>
            <p className="mt-1 text-sm text-slate-400">
              Complete Gradle project targeting unobfuscated Minecraft 26.2, Mojang mappings, Java 25, and Fabric Loader 0.20.1.
            </p>
          </div>
          <ModSourceExplorer manifest={manifest} />
        </section>

        {/* GitHub Actions Compile Instructions */}
        <section id="github-build" className="rounded-xl border border-slate-800 bg-[#111827] p-6 space-y-6">
          <div className="flex flex-wrap items-center justify-between gap-4">
            <div>
              <h2 className="text-xl font-bold text-white">Compile Automatically on GitHub</h2>
              <p className="mt-1 text-sm text-slate-400">
                Included at <span className="font-mono text-slate-200">.github/workflows/build.yml</span> inside the downloaded ZIP (remember to enable hidden files if copying folders manually on macOS/Linux).
              </p>
            </div>
            <div className="flex flex-wrap items-center gap-2.5">
              {buildYml && (
                <button
                  type="button"
                  onClick={() => {
                    const blob = new Blob([buildYml], { type: 'text/yaml' });
                    const url = URL.createObjectURL(blob);
                    const a = document.createElement('a');
                    a.href = url;
                    a.download = 'build.yml';
                    a.click();
                    URL.revokeObjectURL(url);
                  }}
                  className="inline-flex items-center gap-1.5 rounded-lg border border-slate-700 bg-slate-800 px-3.5 py-2 text-xs font-medium text-slate-100 hover:bg-slate-700 transition-colors whitespace-nowrap shrink-0 cursor-pointer"
                >
                  <Download className="h-3.5 w-3.5" />
                  Download build.yml
                </button>
              )}
              <button
                type="button"
                onClick={handleDownloadZip}
                disabled={downloadingZip || manifest.length === 0}
                className="inline-flex items-center gap-2 rounded-lg bg-amber-500 px-4 py-2 text-xs font-semibold text-slate-950 hover:bg-amber-400 disabled:opacity-50 transition-colors whitespace-nowrap shrink-0 cursor-pointer"
              >
                <Download className="h-3.5 w-3.5" />
                {downloadingZip ? 'Packaging...' : 'Download Mod Repo (.zip)'}
              </button>
            </div>
          </div>

          <div className="grid grid-cols-1 gap-6 md:grid-cols-3 border-t border-slate-800 pt-6">
            <div>
              <div className="font-mono text-xs font-semibold text-amber-400">01. Extract & Push</div>
              <p className="mt-1.5 text-xs leading-relaxed text-slate-300">
                Download <span className="font-mono">scape-mod-26.2-github.zip</span>, extract the contents of{' '}
                <span className="font-mono">scape-mod/</span> (including hidden <span className="font-mono">.github/</span>), and push to a new GitHub repository.
              </p>
            </div>
            <div>
              <div className="font-mono text-xs font-semibold text-amber-400">02. GitHub Actions Compiles</div>
              <p className="mt-1.5 text-xs leading-relaxed text-slate-300">
                GitHub Actions provisions Temurin JDK 25 and Gradle 9.5.1, runs <span className="font-mono">gradle build</span>,
                and outputs <span className="font-mono">scape-mod-1.0.0+26.2.jar</span>.
              </p>
            </div>
            <div>
              <div className="font-mono text-xs font-semibold text-amber-400">03. Drop Into Mods Folder</div>
              <p className="mt-1.5 text-xs leading-relaxed text-slate-300">
                Download the <span className="font-mono">scape-mod-26.2</span> artifact from the Actions tab and place the JAR
                into <span className="font-mono">.minecraft/mods/</span> alongside Fabric API.
              </p>
            </div>
          </div>

          {buildYml && (
            <div className="space-y-2.5">
              <p className="text-xs text-slate-400">
                Uploading files manually on GitHub&apos;s website? Hidden <span className="font-mono text-slate-200">.github</span> folders are often skipped by OS file dialogs — click{' '}
                <span className="font-semibold text-slate-200">Add file → Create new file</span> on GitHub, type{' '}
                <span className="font-mono text-amber-300">.github/workflows/build.yml</span> as the path, and paste this workflow:
              </p>
              <div className="rounded-lg border border-slate-800 bg-[#090d15] overflow-hidden">
                <div className="flex items-center justify-between border-b border-slate-800 px-4 py-2">
                  <span className="font-mono text-xs text-slate-300">.github/workflows/build.yml</span>
                  <button
                    type="button"
                    onClick={async () => {
                      await navigator.clipboard.writeText(buildYml);
                      setCopiedYml(true);
                      setTimeout(() => setCopiedYml(false), 1500);
                    }}
                    className="inline-flex items-center gap-1.5 rounded border border-slate-700 bg-slate-800 px-2.5 py-1 text-xs text-slate-200 hover:bg-slate-700 cursor-pointer whitespace-nowrap shrink-0"
                  >
                    {copiedYml ? <Check className="h-3.5 w-3.5 text-emerald-400" /> : <Copy className="h-3.5 w-3.5" />}
                    {copiedYml ? 'Copied' : 'Copy build.yml'}
                  </button>
                </div>
                <pre className="max-h-72 overflow-auto p-4 font-mono text-xs leading-relaxed text-slate-200 whitespace-pre">
                  <code>{buildYml}</code>
                </pre>
              </div>
            </div>
          )}
        </section>
      </main>

      <footer className="border-t border-slate-800/80 py-6 text-center text-xs text-slate-500">
        SCape Mod · Minecraft 26.2 Fabric Client Mod
      </footer>
    </div>
  );
}
