import { Download, FileText, Image as ImageIcon } from "lucide-react";

import { getApiBaseURL } from "@/lib/config";
import { cn } from "@/lib/utils";
import { MensagemAnexo } from "@/types/mensagens";

interface MessageAttachmentsProps {
  anexos?: MensagemAnexo[];
  className?: string;
}

function formatBytes(bytes: number) {
  if (!Number.isFinite(bytes) || bytes <= 0) return "0 B";

  const units = ["B", "KB", "MB", "GB"];
  const exponent = Math.min(Math.floor(Math.log(bytes) / Math.log(1024)), units.length - 1);
  const value = bytes / 1024 ** exponent;

  return `${value.toFixed(value >= 10 || exponent === 0 ? 0 : 1)} ${units[exponent]}`;
}

function AttachmentIcon({ mimeType }: { mimeType: string }) {
  if (mimeType.startsWith("image/")) {
    return <ImageIcon size={16} />;
  }

  return <FileText size={16} />;
}

export function MessageAttachments({ anexos, className }: MessageAttachmentsProps) {
  if (!anexos || anexos.length === 0) return null;

  return (
    <div className={cn("mt-3 space-y-2", className)}>
      {anexos.map((anexo) => (
        <a
          key={anexo.id}
          href={`${getApiBaseURL()}/mensagem/anexo/${anexo.id}/download`}
          target="_blank"
          rel="noreferrer"
          className="flex min-w-0 items-center gap-2 rounded-md border border-current/20 bg-background/10 px-3 py-2 text-xs transition hover:bg-background/20"
          title={anexo.nomeOriginal}
        >
          <span className="shrink-0">
            <AttachmentIcon mimeType={anexo.mimeType} />
          </span>
          <span className="min-w-0 flex-1 truncate">{anexo.nomeOriginal}</span>
          <span className="shrink-0 opacity-70">{formatBytes(anexo.tamanho)}</span>
          <Download size={14} className="shrink-0 opacity-70" />
        </a>
      ))}
    </div>
  );
}
