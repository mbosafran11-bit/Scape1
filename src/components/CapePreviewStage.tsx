import { Download } from 'lucide-react';
import { useState } from 'react';
import { CapeConversionResult } from '../utils/capeConverter';

interface CapePreviewStageProps {
  cape: CapeConversionResult | null;
  loading: boolean;
}

type PreviewTab = 'cape' | 'elytra' | 'sheet';

export function CapePreviewStage({ cape, loading }: CapePreviewStageProps) {
  const [tab, setTab] = useState<PreviewTab>('cape');
  const [animateBreeze, setAnimateBreeze] = useState(true);

  if (loading) {
    return (
      <div className="flex h-[360px] items-center justify-center rounded-xl border border-slate-800 bg-[#0d131f]">
        <p className="text-sm text-slate-400">Converting cape texture...</p>
      </div>
    );
  }

  if (!cape) {
    return (
      <div className="flex h-[360px] flex-col items-center justify-center rounded-xl border border-slate-800 bg-[#0d131f] p-6 text-center">
        <p className="text-sm font-medium text-slate-300">No cape selected</p>
        <p className="mt-1 text-xs text-slate-500">Pick a sample cape or drop a PNG texture to preview Cape and Auto-Elytra conversion.</p>
      </div>
    );
  }

  const handleDownloadSheet = () => {
    const link = document.createElement('a');
    link.href = cape.sheetDataUrl;
    const base = cape.name.replace(/\.png$/i, '');
    link.download = `${base}_converted_${cape.outputWidth}x${cape.outputHeight}.png`;
    link.click();
  };

  return (
    <div className="flex flex-col rounded-xl border border-slate-800 bg-[#111827] overflow-hidden">
      <div className="flex flex-wrap items-center justify-between gap-3 border-b border-slate-800 px-4 py-3">
        <div className="flex items-center gap-1 rounded-lg bg-[#0b0f17] p-1 border border-slate-800">
          {(['cape', 'elytra', 'sheet'] as const).map((mode) => (
            <button
              key={mode}
              type="button"
              onClick={() => setTab(mode)}
              className={`px-3 py-1.5 text-xs font-medium rounded-md transition-colors whitespace-nowrap shrink-0 cursor-pointer ${
                tab === mode
                  ? 'bg-amber-500 text-slate-950 font-semibold'
                  : 'text-slate-400 hover:text-slate-100'
              }`}
            >
              {mode === 'cape' ? 'Cape Preview' : mode === 'elytra' ? 'Auto Elytra' : 'Unified 2:1 Sheet'}
            </button>
          ))}
        </div>

        <div className="flex items-center gap-3">
          {tab === 'cape' && (
            <button
              type="button"
              onClick={() => setAnimateBreeze((v) => !v)}
              className="px-2.5 py-1.5 text-xs font-medium text-slate-300 hover:text-white border border-slate-700 rounded-lg transition-colors whitespace-nowrap shrink-0 cursor-pointer"
            >
              {animateBreeze ? 'Pause Sway' : 'Animate Sway'}
            </button>
          )}
          <button
            type="button"
            onClick={handleDownloadSheet}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium text-slate-100 bg-slate-800 hover:bg-slate-700 border border-slate-700 rounded-lg transition-colors whitespace-nowrap shrink-0 cursor-pointer"
          >
            <Download className="w-3.5 h-3.5" />
            Save Converted PNG
          </button>
        </div>
      </div>

      <div className="relative flex min-h-[290px] items-center justify-center bg-[#090d15] p-6">
        {tab === 'cape' && (
          <div className="flex flex-col items-center gap-4">
            <div
              className="relative transition-transform duration-300"
              style={{
                transform: animateBreeze ? 'perspective(500px) rotateX(8deg) rotateY(-8deg)' : 'none',
              }}
            >
              <img
                src={cape.capeFrontDataUrl}
                alt={`${cape.name} cape front`}
                referrerPolicy="no-referrer"
                className="pixelated h-52 w-[130px] shadow-2xl ring-1 ring-white/10"
              />
            </div>
            <div className="flex items-center gap-2 text-xs text-slate-400">
              <span>{cape.formatLabel}</span>
              <span aria-hidden="true">·</span>
              <span className="font-mono tabular-nums">{cape.sourceWidth}×{cape.sourceHeight}</span>
            </div>
          </div>
        )}

        {tab === 'elytra' && (
          <div className="flex flex-col items-center gap-4">
            <div className="flex items-center gap-3">
              <img
                src={cape.elytraWingDataUrl}
                alt={`${cape.name} left elytra wing`}
                referrerPolicy="no-referrer"
                className="pixelated h-52 w-[104px] -rotate-6 drop-shadow-xl"
              />
              <img
                src={cape.elytraWingDataUrl}
                alt={`${cape.name} right elytra wing`}
                referrerPolicy="no-referrer"
                className="pixelated h-52 w-[104px] rotate-6 scale-x-[-1] drop-shadow-xl"
              />
            </div>
            <div className="flex items-center gap-2 text-xs text-slate-400">
              <span>{cape.elytraAutoGenerated ? 'Auto-converted from cape front' : 'Native Elytra artwork preserved'}</span>
              <span aria-hidden="true">·</span>
              <span className="font-mono tabular-nums">{cape.outputWidth}×{cape.outputHeight}</span>
            </div>
          </div>
        )}

        {tab === 'sheet' && (
          <div className="flex flex-col items-center gap-4 w-full">
            <div className="relative border border-slate-700 bg-[linear-gradient(45deg,#111827_25%,transparent_25%),linear-gradient(-45deg,#111827_25%,transparent_25%),linear-gradient(45deg,transparent_75%,#111827_75%),linear-gradient(-45deg,transparent_75%,#111827_75%)] bg-[length:16px_16px] bg-[position:0_0,0_8px,8px_-8px,-8px_0]">
              <img
                src={cape.sheetDataUrl}
                alt={`${cape.name} unified 2:1 sheet`}
                referrerPolicy="no-referrer"
                className="pixelated w-[448px] max-w-full aspect-[2/1]"
              />
            </div>
            <div className="flex flex-wrap items-center justify-center gap-3 text-xs text-slate-400">
              <span>Cape UV: 0..22</span>
              <span aria-hidden="true">·</span>
              <span>Elytra UV: 22..46</span>
              <span aria-hidden="true">·</span>
              <span className="font-mono tabular-nums">Output: {cape.outputWidth}×{cape.outputHeight}</span>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
