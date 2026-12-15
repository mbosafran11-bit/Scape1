import { FolderOpen, Plus, Trash2, UploadCloud, X } from 'lucide-react';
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
  const [uploadNote, setUploadNote] = useState<string | null>(null);

  const selectedCape = capes.find((c) => c.name === selectedName) ?? capes[0] ?? null;

  return (
    <div className="rounded-xl border border-slate-800 bg-[#111827] overflow-hidden">
      <div className="flex flex-wrap items-center justify-between gap-4 border-b border-slate-800 px-5 py-3.5">
        <div>
          <h3 className="text-base font-semibold text-slate-100">In-Game UI & Vanilla Button Style</h3>
          <p className="text-xs text-slate-400">
            Click the Minecraft-styled SCape button next to Minecraft Realms (transparent cape icon, no black box) to open the manager.
          </p>
        </div>
        <div className="flex items-center gap-2 text-xs text-slate-400">
          <span>Active Cape:</span>
          <span className="font-mono text-amber-400">{activeCapeName ?? 'None'}</span>
        </div>
      </div>

      <div className="relative flex min-h-[390px] items-center justify-center bg-[#181f2b] p-6">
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

              {/* Original Minecraft-styled button with transparent cape icon */}
              <button
                type="button"
                onClick={() => setModalOpen(true)}
                title="Open SCape Cape Manager"
                className="group relative flex h-8 w-8 shrink-0 items-center justify-center rounded-sm border border-black/85 bg-[#6b6d73] hover:bg-[#7b8494] shadow-[inset_0_1px_0_rgba(255,255,255,0.28),inset_0_-1px_0_rgba(0,0,0,0.35)] transition-colors cursor-pointer focus-visible:outline-2 focus-visible:outline-white"
              >
                <img
                  src="/mod-assets/cape_icon.png"
                  alt="SCape icon button"
                  referrerPolicy="no-referrer"
                  className="pixelated h-5 w-5 object-contain transition-transform duration-150 group-hover:scale-105"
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
            <span>Minecraft 26.2 (Fabric + Paper Sync)</span>
            <span>Click the cape button →</span>
          </div>
        </div>

        {/* Simulated Vanilla-Styled In-Game SCape Manager Screen */}
        {modalOpen && (
          <div className="absolute inset-0 z-10 flex items-center justify-center bg-black/75 p-4 backdrop-blur-[2px]">
            <div className="w-full max-w-[590px] rounded border border-neutral-600 bg-[#141414]/95 p-4 shadow-2xl">
              <div className="flex items-center justify-between border-b border-neutral-700 pb-2.5">
                <div>
                  <h4 className="text-sm font-semibold text-white">SCape Manager</h4>
                  <p className="text-[11px] text-[#a0a0a0]">
                    {uploadNote ?? 'Drop .png or choose a cape · Paper Server Sync supported'}
                  </p>
                </div>
                <button
                  type="button"
                  onClick={() => setModalOpen(false)}
                  className="inline-flex items-center gap-1 rounded-sm border border-black bg-[#6b6d73] hover:bg-[#7b8494] px-3 py-1 text-xs font-medium text-white shadow-[inset_0_1px_0_rgba(255,255,255,0.25)] cursor-pointer"
                >
                  <X className="h-3.5 w-3.5" />
                  Done
                </button>
              </div>

              <div className="mt-3 grid grid-cols-1 gap-3 sm:grid-cols-2">
                <div className="flex flex-col justify-between rounded-sm border border-neutral-600 bg-black/75 p-2.5">
                  <div className="max-h-[195px] space-y-1 overflow-y-auto pr-1">
                    {capes.length === 0 ? (
                      <p className="p-3 text-xs text-[#a0a0a0]">No capes loaded. Add a PNG file below.</p>
                    ) : (
                      capes.map((c) => {
                        const isSel = selectedCape?.name === c.name;
                        const isOn = activeCapeName === c.name;
                        return (
                          <button
                            key={c.name}
                            type="button"
                            onClick={() => setSelectedName(c.name)}
                            className={`flex w-full items-center justify-between rounded-sm px-2.5 py-1.5 text-left transition-colors cursor-pointer ${
                              isSel
                                ? 'bg-black/80 ring-1 ring-white'
                                : 'hover:bg-white/10'
                            }`}
                          >
                            <div className="min-w-0">
                              <div className="truncate text-xs font-medium text-white">{c.name}</div>
                              <div className="truncate text-[10px] text-[#a0a0a0] font-mono">
                                {c.sourceWidth}×{c.sourceHeight} · {c.formatId}
                              </div>
                            </div>
                            {isOn && <span className="ml-2 text-[10px] font-bold text-[#55ff55] font-mono">[ON]</span>}
                          </button>
                        );
                      })
                    )}
                  </div>

                  <div className="mt-2.5 flex items-center gap-1.5 pt-2 border-t border-neutral-700">
                    <label className="inline-flex flex-1 items-center justify-center gap-1.5 rounded-sm border border-black bg-[#6b6d73] hover:bg-[#7b8494] px-2.5 py-1.5 text-xs font-medium text-white shadow-[inset_0_1px_0_rgba(255,255,255,0.25)] cursor-pointer">
                      <Plus className="h-3.5 w-3.5" />
                      Add (.png)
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
                      title="Opens config/scape/capes/"
                      className="inline-flex items-center gap-1 rounded-sm border border-black bg-[#6b6d73] px-2.5 py-1.5 text-[11px] text-white shadow-[inset_0_1px_0_rgba(255,255,255,0.25)]"
                    >
                      <FolderOpen className="h-3.5 w-3.5" />
                    </span>
                  </div>
                </div>

                <div className="flex flex-col justify-between rounded-sm border border-neutral-600 bg-black/75 p-2.5">
                  <div className="flex h-[136px] items-center justify-center">
                    {selectedCape ? (
                      simView === 'cape' ? (
                        <img
                          src={selectedCape.capeFrontDataUrl}
                          alt={selectedCape.name}
                          referrerPolicy="no-referrer"
                          className="pixelated h-28 w-[70px] shadow-lg"
                        />
                      ) : (
                        <div className="flex items-center gap-2">
                          <img
                            src={selectedCape.elytraWingDataUrl}
                            alt="Left wing"
                            referrerPolicy="no-referrer"
                            className="pixelated h-28 w-14 -rotate-6"
                          />
                          <img
                            src={selectedCape.elytraWingDataUrl}
                            alt="Right wing"
                            referrerPolicy="no-referrer"
                            className="pixelated h-28 w-14 rotate-6 scale-x-[-1]"
                          />
                        </div>
                      )
                    ) : (
                      <span className="text-xs text-[#a0a0a0]">Select a cape</span>
                    )}
                  </div>

                  <div className="space-y-1.5">
                    <div className="grid grid-cols-2 gap-1.5">
                      <button
                        type="button"
                        onClick={() => setSimView('cape')}
                        className={`rounded-sm border border-black py-1 text-xs font-medium cursor-pointer shadow-[inset_0_1px_0_rgba(255,255,255,0.2)] ${
                          simView === 'cape' ? 'bg-[#46494f] text-neutral-300' : 'bg-[#6b6d73] text-white hover:bg-[#7b8494]'
                        }`}
                      >
                        Cape
                      </button>
                      <button
                        type="button"
                        onClick={() => setSimView('elytra')}
                        className={`rounded-sm border border-black py-1 text-xs font-medium cursor-pointer shadow-[inset_0_1px_0_rgba(255,255,255,0.2)] ${
                          simView === 'elytra' ? 'bg-[#46494f] text-neutral-300' : 'bg-[#6b6d73] text-white hover:bg-[#7b8494]'
                        }`}
                      >
                        Elytra
                      </button>
                    </div>
                    <div className="flex items-center gap-1.5">
                      <button
                        type="button"
                        disabled={!selectedCape}
                        onClick={() => {
                          if (selectedCape) {
                            onEquip(selectedCape.name);
                            setUploadNote(`Equipped ${selectedCape.name}`);
                          }
                        }}
                        className="flex-1 rounded-sm border border-black bg-[#6b6d73] hover:bg-[#7b8494] disabled:opacity-40 py-1.5 text-xs font-medium text-white shadow-[inset_0_1px_0_rgba(255,255,255,0.25)] cursor-pointer"
                      >
                        Equip
                      </button>
                      <button
                        type="button"
                        disabled={!activeCapeName}
                        onClick={() => {
                          onEquip(null);
                          setUploadNote('Local cape unequipped');
                        }}
                        className="rounded-sm border border-black bg-[#6b6d73] hover:bg-[#7b8494] disabled:opacity-40 px-2.5 py-1.5 text-xs text-white shadow-[inset_0_1px_0_rgba(255,255,255,0.25)] cursor-pointer"
                      >
                        Unequip
                      </button>
                      <button
                        type="button"
                        disabled={!selectedCape}
                        onClick={() => selectedCape && onRemove(selectedCape.name)}
                        title="Remove cape"
                        className="rounded-sm border border-black bg-[#6b6d73] hover:bg-[#7b8494] disabled:opacity-40 p-1.5 text-rose-300 shadow-[inset_0_1px_0_rgba(255,255,255,0.25)] cursor-pointer"
                      >
                        <Trash2 className="h-3.5 w-3.5" />
                      </button>
                    </div>
                    <button
                      type="button"
                      disabled={!selectedCape}
                      onClick={() =>
                        selectedCape &&
                        setUploadNote(`Uploaded ${selectedCape.name} to Paper server (1/1 slot used · /scape capes)`)
                      }
                      className="inline-flex w-full items-center justify-center gap-1.5 rounded-sm border border-black bg-[#6b6d73] hover:bg-[#7b8494] disabled:opacity-40 py-1.5 text-xs font-medium text-white shadow-[inset_0_1px_0_rgba(255,255,255,0.25)] cursor-pointer"
                    >
                      <UploadCloud className="h-3.5 w-3.5" />
                      Upload Cape to Server (1 Max)
                    </button>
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
