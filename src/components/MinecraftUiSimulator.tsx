import { FolderOpen, Plus, Trash2, X } from 'lucide-react';
import { useState } from 'react';
import { CapeConversionResult } from '../utils/capeConverter';

interface MinecraftUiSimulatorProps {
  capes: CapeConversionResult[];
  activeCapeName: string | null;
  onEquip: (name: string | null) => void;
  onRemove: (name: string) => void;
  onUploadFile: (file: File) => void;
}

export function MinecraftUiSimulator({
  capes,
  activeCapeName,
  onEquip,
  onRemove,
  onUploadFile,
}: MinecraftUiSimulatorProps) {
  const [modalOpen, setModalOpen] = useState(false);
  const [selectedName, setSelectedName] = useState<string | null>(capes[0]?.name ?? null);
  const [simView, setSimView] = useState<'cape' | 'elytra'>('cape');

  const selectedCape = capes.find((c) => c.name === selectedName) ?? capes[0] ?? null;

  return (
    <div className="rounded-xl border border-slate-800 bg-[#111827] overflow-hidden">
      <div className="flex flex-wrap items-center justify-between gap-4 border-b border-slate-800 px-5 py-3.5">
        <div>
          <h3 className="text-base font-semibold text-slate-100">In-Game UI & Button Behavior</h3>
          <p className="text-xs text-slate-400">
            Click the transparent SCape button next to Minecraft Realms (black box removed) to open the in-game manager.
          </p>
        </div>
        <div className="flex items-center gap-2 text-xs text-slate-400">
          <span>Active Cape:</span>
          <span className="font-mono text-amber-400">{activeCapeName ?? 'None'}</span>
        </div>
      </div>

      <div className="relative flex min-h-[370px] items-center justify-center bg-[#181f2b] p-6">
        {/* Simulated Minecraft 26.2 Title Screen */}
        <div className="w-full max-w-[640px] rounded-lg border border-slate-700/80 bg-[radial-gradient(ellipse_at_top,#293448_0%,#141923_70%)] p-6 shadow-xl">
          <div className="mb-6 text-center">
            <div className="inline-block tracking-wider text-2xl sm:text-3xl font-bold text-slate-100 drop-shadow-[0_3px_0_rgba(0,0,0,0.7)]">
              MINECRAFT
            </div>
            <div className="text-[11px] font-semibold tracking-[0.28em] text-slate-300">
              JAVA EDITION · 26.2
            </div>
          </div>

          <div className="mx-auto flex max-w-[270px] flex-col gap-2">
            <div className="h-8 rounded-sm border border-black/80 bg-[#6b6d73] flex items-center justify-center text-xs font-medium text-white shadow-[inset_0_1px_0_rgba(255,255,255,0.28)]">
              Singleplayer
            </div>
            <div className="h-8 rounded-sm border border-black/80 bg-[#6b6d73] flex items-center justify-center text-xs font-medium text-white shadow-[inset_0_1px_0_rgba(255,255,255,0.28)]">
              Multiplayer
            </div>
            <div className="relative flex items-center gap-2">
              <div className="h-8 flex-1 rounded-sm border border-black/80 bg-[#6b6d73] flex items-center justify-center text-xs font-medium text-white shadow-[inset_0_1px_0_rgba(255,255,255,0.28)]">
                Minecraft Realms
              </div>

              {/* Transparent SCape Button — NO black background */}
              <button
                type="button"
                onClick={() => setModalOpen(true)}
                title="Open SCape Cape Manager"
                className="group relative flex h-8 w-8 shrink-0 items-center justify-center rounded-sm transition-all duration-150 hover:bg-white/15 hover:ring-1 hover:ring-amber-400 cursor-pointer focus-visible:outline-2 focus-visible:outline-amber-400"
              >
                <img
                  src="/mod-assets/cape_icon.png"
                  alt="SCape icon button"
                  referrerPolicy="no-referrer"
                  className="pixelated h-6 w-6 object-contain transition-transform duration-150 group-hover:scale-110"
                />
              </button>
            </div>

            <div className="mt-2 grid grid-cols-2 gap-2">
              <div className="h-8 rounded-sm border border-black/80 bg-[#6b6d73] flex items-center justify-center text-xs font-medium text-white shadow-[inset_0_1px_0_rgba(255,255,255,0.28)]">
                Options...
              </div>
              <div className="h-8 rounded-sm border border-black/80 bg-[#6b6d73] flex items-center justify-center text-xs font-medium text-white shadow-[inset_0_1px_0_rgba(255,255,255,0.28)]">
                Quit Game
              </div>
            </div>
          </div>

          <div className="mt-6 flex items-center justify-between text-[11px] text-slate-400 font-mono">
            <span>Minecraft 26.2 (Fabric)</span>
            <span>Click the cape icon →</span>
          </div>
        </div>

        {/* Simulated In-Game SCape Manager Screen */}
        {modalOpen && (
          <div className="absolute inset-0 z-10 flex items-center justify-center bg-black/70 p-4">
            <div className="w-full max-w-[580px] rounded-md border border-slate-700 bg-[#10141d] p-4 shadow-2xl">
              <div className="flex items-center justify-between border-b border-slate-800 pb-2.5">
                <div>
                  <h4 className="text-sm font-semibold text-white">SCape Manager</h4>
                  <p className="text-[11px] text-slate-400">Client-Side Capes · Original / SkinMC / LabyMod → Auto Elytra</p>
                </div>
                <button
                  type="button"
                  onClick={() => setModalOpen(false)}
                  className="inline-flex items-center gap-1 rounded border border-slate-700 bg-slate-800 px-2.5 py-1 text-xs text-slate-200 hover:bg-slate-700 cursor-pointer"
                >
                  <X className="h-3.5 w-3.5" />
                  Done
                </button>
              </div>

              <div className="mt-3 grid grid-cols-1 gap-3 sm:grid-cols-2">
                <div className="flex flex-col justify-between rounded border border-slate-800 bg-[#0a0d14] p-2.5">
                  <div className="max-h-[190px] space-y-1.5 overflow-y-auto pr-1">
                    {capes.length === 0 ? (
                      <p className="p-3 text-xs text-slate-500">No capes loaded. Add a PNG file below.</p>
                    ) : (
                      capes.map((c) => {
                        const isSel = selectedCape?.name === c.name;
                        const isOn = activeCapeName === c.name;
                        return (
                          <button
                            key={c.name}
                            type="button"
                            onClick={() => setSelectedName(c.name)}
                            className={`flex w-full items-center justify-between rounded px-2.5 py-1.5 text-left transition-colors cursor-pointer ${
                              isSel ? 'bg-slate-800 ring-1 ring-amber-400' : 'hover:bg-slate-900'
                            }`}
                          >
                            <div className="min-w-0">
                              <div className="truncate text-xs font-medium text-slate-100">{c.name}</div>
                              <div className="truncate text-[10px] text-slate-400 font-mono">
                                {c.sourceWidth}×{c.sourceHeight} · {c.formatId}
                              </div>
                            </div>
                            {isOn && <span className="ml-2 text-[10px] font-bold text-emerald-400 font-mono">ON</span>}
                          </button>
                        );
                      })
                    )}
                  </div>

                  <div className="mt-2.5 flex items-center gap-1.5 pt-2 border-t border-slate-800">
                    <label className="inline-flex flex-1 items-center justify-center gap-1.5 rounded bg-slate-800 hover:bg-slate-700 px-2.5 py-1.5 text-xs font-medium text-slate-100 cursor-pointer">
                      <Plus className="h-3.5 w-3.5" />
                      Add Cape (.png)
                      <input
                        type="file"
                        accept="image/png"
                        className="hidden"
                        onChange={(e) => {
                          const file = e.target.files?.[0];
                          if (file) {
                            onUploadFile(file);
                            setSelectedName(file.name);
                          }
                          e.target.value = '';
                        }}
                      />
                    </label>
                    <span
                      title="In-game opens config/scape/capes/"
                      className="inline-flex items-center gap-1 rounded border border-slate-700 px-2 py-1.5 text-[11px] text-slate-400"
                    >
                      <FolderOpen className="h-3.5 w-3.5" />
                    </span>
                  </div>
                </div>

                <div className="flex flex-col justify-between rounded border border-slate-800 bg-[#0a0d14] p-2.5">
                  <div className="flex h-[150px] items-center justify-center">
                    {selectedCape ? (
                      simView === 'cape' ? (
                        <img
                          src={selectedCape.capeFrontDataUrl}
                          alt={selectedCape.name}
                          referrerPolicy="no-referrer"
                          className="pixelated h-32 w-20 shadow-lg"
                        />
                      ) : (
                        <div className="flex items-center gap-2">
                          <img
                            src={selectedCape.elytraWingDataUrl}
                            alt="Left wing"
                            referrerPolicy="no-referrer"
                            className="pixelated h-32 w-16 -rotate-6"
                          />
                          <img
                            src={selectedCape.elytraWingDataUrl}
                            alt="Right wing"
                            referrerPolicy="no-referrer"
                            className="pixelated h-32 w-16 rotate-6 scale-x-[-1]"
                          />
                        </div>
                      )
                    ) : (
                      <span className="text-xs text-slate-500">Select a cape</span>
                    )}
                  </div>

                  <div className="space-y-1.5">
                    <div className="grid grid-cols-2 gap-1.5">
                      <button
                        type="button"
                        onClick={() => setSimView('cape')}
                        className={`rounded py-1 text-xs font-medium cursor-pointer ${
                          simView === 'cape' ? 'bg-amber-500 text-slate-950' : 'bg-slate-800 text-slate-300'
                        }`}
                      >
                        Cape
                      </button>
                      <button
                        type="button"
                        onClick={() => setSimView('elytra')}
                        className={`rounded py-1 text-xs font-medium cursor-pointer ${
                          simView === 'elytra' ? 'bg-amber-500 text-slate-950' : 'bg-slate-800 text-slate-300'
                        }`}
                      >
                        Elytra
                      </button>
                    </div>
                    <div className="flex items-center gap-1.5">
                      <button
                        type="button"
                        disabled={!selectedCape}
                        onClick={() => selectedCape && onEquip(selectedCape.name)}
                        className="flex-1 rounded bg-emerald-600 hover:bg-emerald-500 disabled:opacity-40 py-1.5 text-xs font-medium text-white cursor-pointer"
                      >
                        Equip
                      </button>
                      <button
                        type="button"
                        disabled={!activeCapeName}
                        onClick={() => onEquip(null)}
                        className="rounded bg-slate-800 hover:bg-slate-700 disabled:opacity-40 px-2.5 py-1.5 text-xs text-slate-200 cursor-pointer"
                      >
                        Unequip
                      </button>
                      <button
                        type="button"
                        disabled={!selectedCape}
                        onClick={() => selectedCape && onRemove(selectedCape.name)}
                        title="Remove cape"
                        className="rounded bg-rose-950/70 hover:bg-rose-900 disabled:opacity-40 p-1.5 text-rose-300 cursor-pointer"
                      >
                        <Trash2 className="h-3.5 w-3.5" />
                      </button>
                    </div>
                  </div>
                </div>
              </div>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
