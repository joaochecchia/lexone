import { Fragment, type ReactNode } from "react";

import { cn } from "@/lib/utils";

type MessageBlock =
  | {
      type: "paragraph";
      lines: string[];
    }
  | {
      type: "list";
      ordered: boolean;
      items: string[];
    };

interface MessageTextProps {
  text: string;
  className?: string;
}

const bulletItemRegex = /^\s*(?:[-*\u2022])\s+(.+)$/;
const orderedItemRegex = /^\s*\d+[.)]\s+(.+)$/;
const indentedLineRegex = /^\s{2,}\S/;

function parseMessageText(text: string): MessageBlock[] {
  const lines = text.replace(/\r\n/g, "\n").replace(/\r/g, "\n").split("\n");
  const blocks: MessageBlock[] = [];
  let paragraphLines: string[] = [];
  let currentList: Extract<MessageBlock, { type: "list" }> | null = null;

  const flushParagraph = () => {
    if (paragraphLines.length === 0) return;
    blocks.push({ type: "paragraph", lines: paragraphLines });
    paragraphLines = [];
  };

  const flushList = () => {
    if (!currentList || currentList.items.length === 0) return;
    blocks.push(currentList);
    currentList = null;
  };

  for (const line of lines) {
    if (line.trim() === "") {
      flushParagraph();
      flushList();
      continue;
    }

    const orderedMatch = line.match(orderedItemRegex);
    const bulletMatch = line.match(bulletItemRegex);

    if (orderedMatch || bulletMatch) {
      flushParagraph();

      const ordered = Boolean(orderedMatch);
      const itemText = orderedMatch?.[1] ?? bulletMatch?.[1] ?? "";

      if (!currentList || currentList.ordered !== ordered) {
        flushList();
        currentList = { type: "list", ordered, items: [] };
      }

      currentList.items.push(itemText);
      continue;
    }

    if (currentList && indentedLineRegex.test(line)) {
      const lastItemIndex = currentList.items.length - 1;
      if (lastItemIndex >= 0) {
        currentList.items[lastItemIndex] += `\n${line.trim()}`;
        continue;
      }
    }

    flushList();
    paragraphLines.push(line);
  }

  flushParagraph();
  flushList();

  return blocks;
}

function renderInline(text: string, keyPrefix: string): ReactNode[] {
  const parts = text.split(/(\*\*[^*]+\*\*|__[^_]+__)/g);

  return parts.map((part, index) => {
    const key = `${keyPrefix}-inline-${index}`;
    const isBold =
      (part.startsWith("**") && part.endsWith("**")) ||
      (part.startsWith("__") && part.endsWith("__"));

    if (isBold) {
      return (
        <strong key={key} className="font-semibold">
          {part.slice(2, -2)}
        </strong>
      );
    }

    return <Fragment key={key}>{part}</Fragment>;
  });
}

function renderLines(text: string, keyPrefix: string) {
  return text.split("\n").map((line, index) => (
    <Fragment key={`${keyPrefix}-line-${index}`}>
      {index > 0 && <br />}
      {renderInline(line, `${keyPrefix}-${index}`)}
    </Fragment>
  ));
}

export function MessageText({ text, className }: MessageTextProps) {
  const blocks = parseMessageText(text);

  if (blocks.length === 0) return null;

  return (
    <div className={cn("space-y-2 text-sm leading-relaxed break-words", className)}>
      {blocks.map((block, blockIndex) => {
        if (block.type === "paragraph") {
          return (
            <p key={`paragraph-${blockIndex}`} className="whitespace-pre-wrap">
              {block.lines.map((line, lineIndex) => (
                <Fragment key={`paragraph-${blockIndex}-${lineIndex}`}>
                  {lineIndex > 0 && <br />}
                  {renderInline(line, `paragraph-${blockIndex}-${lineIndex}`)}
                </Fragment>
              ))}
            </p>
          );
        }

        const ListTag = block.ordered ? "ol" : "ul";

        return (
          <ListTag
            key={`list-${blockIndex}`}
            className={cn(
              "space-y-1 pl-5 marker:text-current",
              block.ordered ? "list-decimal" : "list-disc"
            )}
          >
            {block.items.map((item, itemIndex) => (
              <li key={`list-${blockIndex}-${itemIndex}`} className="pl-1">
                <span className="whitespace-pre-wrap">
                  {renderLines(item, `list-${blockIndex}-${itemIndex}`)}
                </span>
              </li>
            ))}
          </ListTag>
        );
      })}
    </div>
  );
}
