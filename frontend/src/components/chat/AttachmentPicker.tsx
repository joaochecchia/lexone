import { ChangeEvent, useRef } from "react";
import { FileText, Image as ImageIcon, Paperclip, X } from "lucide-react";
import { toast } from "sonner";

import { Button } from "@/components/ui/button";
import { cn } from "@/lib/utils";

interface AttachmentPickerProps {
  files: File[];
  onChange: (files: File[]) => void;
  disabled?: boolean;
}

const ACCEPTED_FILE_TYPES = [
  "application/pdf",
  "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
  "image/png",
  "image/jpeg",
];

const ACCEPTED_EXTENSIONS = [".pdf", ".docx", ".png", ".jpg", ".jpeg"];
const MAX_FILE_SIZE = 10 * 1024 * 1024;
const MAX_FILES = 5;

function formatBytes(bytes: number) {
  const units = ["B", "KB", "MB"];
  const exponent = Math.min(Math.floor(Math.log(Math.max(bytes, 1)) / Math.log(1024)), units.length - 1);
  const value = bytes / 1024 ** exponent;
  return `${value.toFixed(value >= 10 || exponent === 0 ? 0 : 1)} ${units[exponent]}`;
}

function isAccepted(file: File) {
  const dotIndex = file.name.lastIndexOf(".");
  const extension = dotIndex >= 0 ? file.name.slice(dotIndex).toLowerCase() : "";
  return ACCEPTED_FILE_TYPES.includes(file.type) || ACCEPTED_EXTENSIONS.includes(extension);
}

function FileIcon({ file }: { file: File }) {
  if (file.type.startsWith("image/")) {
    return <ImageIcon size={14} />;
  }

  return <FileText size={14} />;
}

export function AttachmentPicker({ files, onChange, disabled }: AttachmentPickerProps) {
  const inputRef = useRef<HTMLInputElement>(null);

  const handleSelect = (event: ChangeEvent<HTMLInputElement>) => {
    const selected = Array.from(event.target.files ?? []);
    event.target.value = "";

    if (selected.length === 0) return;

    const nextFiles = [...files];
    for (const file of selected) {
      if (nextFiles.length >= MAX_FILES) {
        toast.error(`Limite de ${MAX_FILES} anexos por mensagem`);
        break;
      }

      if (!isAccepted(file)) {
        toast.error(`${file.name} não é um tipo permitido`);
        continue;
      }

      if (file.size > MAX_FILE_SIZE) {
        toast.error(`${file.name} excede ${formatBytes(MAX_FILE_SIZE)}`);
        continue;
      }

      nextFiles.push(file);
    }

    onChange(nextFiles);
  };

  const removeFile = (index: number) => {
    onChange(files.filter((_, fileIndex) => fileIndex !== index));
  };

  return (
    <div className="space-y-2">
      <input
        ref={inputRef}
        type="file"
        multiple
        accept=".pdf,.docx,.png,.jpg,.jpeg,application/pdf,application/vnd.openxmlformats-officedocument.wordprocessingml.document,image/png,image/jpeg"
        className="hidden"
        onChange={handleSelect}
        disabled={disabled}
      />

      {files.length > 0 && (
        <div className="flex flex-wrap gap-2">
          {files.map((file, index) => (
            <div
              key={`${file.name}-${file.size}-${index}`}
              className="flex max-w-full items-center gap-2 rounded-md border bg-background px-2 py-1 text-xs"
              title={file.name}
            >
              <FileIcon file={file} />
              <span className="max-w-40 truncate">{file.name}</span>
              <span className="shrink-0 text-muted-foreground">{formatBytes(file.size)}</span>
              <button
                type="button"
                className="rounded-sm opacity-70 transition hover:opacity-100"
                onClick={() => removeFile(index)}
                disabled={disabled}
                title="Remover anexo"
              >
                <X size={14} />
              </button>
            </div>
          ))}
        </div>
      )}

      <Button
        type="button"
        variant="outline"
        size="icon"
        className={cn("shrink-0")}
        onClick={() => inputRef.current?.click()}
        disabled={disabled || files.length >= MAX_FILES}
        title="Adicionar anexo"
      >
        <Paperclip size={18} />
      </Button>
    </div>
  );
}
