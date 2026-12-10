import { Layout } from "@/components/Layout";
import {
  Card,
  CardContent,
  CardHeader,
  CardTitle,
} from "@/components/ui/card";
import { Button } from "@/components/ui/button";
import { Textarea } from "@/components/ui/textarea";

import { Send, Bot, User, BotOff, Loader2 } from "lucide-react";

import { useEffect, useRef, useState } from "react";
import { useAuth } from "@/contexts/AuthContext";
import { useChat } from "@/contexts/ChatContext";
import { MessageText } from "@/components/chat/MessageText";
import { AttachmentPicker } from "@/components/chat/AttachmentPicker";
import { MessageAttachments } from "@/components/chat/MessageAttachments";
import { toast } from "sonner";

export default function Chat() {
  /* =======================
     Context
  ======================= */

  const {
    mensagens,
    chatAtivo,
    loading,
    page,
    setPage,
    hasMoreMensagens,
    carregandoMais,
    carregarMensagens,
    enviarMensagem,
    togglearIA,
  } = useChat();
  const { user } = useAuth();

  /* =======================
     State local
  ======================= */

  const [newMessage, setNewMessage] = useState("");
  const [selectedFiles, setSelectedFiles] = useState<File[]>([]);
  const [sendingMessage, setSendingMessage] = useState(false);
  const [togglingIA, setTogglingIA] = useState(false);

  /* =======================
     Refs de scroll
  ======================= */

  const containerRef = useRef<HTMLDivElement>(null);
  const bottomRef = useRef<HTMLDivElement>(null);
  const firstLoadRef = useRef(true);
  const shouldStickToBottomRef = useRef(true);
  const loadingMoreRef = useRef(false);

  /* =======================
     Load inicial
  ======================= */

  useEffect(() => {
    if (!chatAtivo) return;

    setPage(0);
    carregarMensagens(chatAtivo.id, 0);
    firstLoadRef.current = true;
  }, [chatAtivo]);

  /* =======================
     Scroll automático (somente 1ª vez)
  ======================= */

  useEffect(() => {
    if (firstLoadRef.current) {
      bottomRef.current?.scrollIntoView({ behavior: "auto" });
      firstLoadRef.current = false;
      return;
    }

    if (shouldStickToBottomRef.current) {
      bottomRef.current?.scrollIntoView({ behavior: "smooth" });
    }
  }, [mensagens]);

  /* =======================
     Scroll infinito (para cima)
  ======================= */

  const handleScroll = async () => {
    const container = containerRef.current;
    if (!container || !chatAtivo) return;

    shouldStickToBottomRef.current =
      container.scrollHeight - container.scrollTop - container.clientHeight < 80;

    if (
      container.scrollTop <= 20 &&
      hasMoreMensagens &&
      !carregandoMais &&
      !loadingMoreRef.current
    ) {
      loadingMoreRef.current = true;
      const nextPage = page + 1;
      const prevHeight = container.scrollHeight;

      setPage(nextPage);
      await carregarMensagens(chatAtivo.id, nextPage);

      requestAnimationFrame(() => {
        const updatedContainer = containerRef.current;
        if (!updatedContainer) return;
        const newHeight = updatedContainer.scrollHeight;
        updatedContainer.scrollTop = newHeight - prevHeight;
        loadingMoreRef.current = false;
      });
    }
  };

  /* =======================
     Enviar mensagem
  ======================= */

  const handleSend = async () => {
    if ((!newMessage.trim() && selectedFiles.length === 0) || !chatAtivo || sendingMessage) return;
    shouldStickToBottomRef.current = true;

    setSendingMessage(true);
    const enviado = await enviarMensagem(newMessage, selectedFiles);
    setSendingMessage(false);

    if (enviado) {
      setNewMessage("");
      setSelectedFiles([]);
      return;
    }

    toast.error("Erro ao enviar mensagem");
  };

  /* =======================
     Loading
  ======================= */

  if (loading) {
    return (
      <Layout>
        <div className="text-center mt-10">
          Carregando mensagens...
        </div>
      </Layout>
    );
  }

  if (!chatAtivo) {
    return (
      <Layout>
        <div className="text-center mt-10">
          Nenhum chat disponível.
        </div>
      </Layout>
    );
  }

  /* =======================
     Render
  ======================= */

  return (
    <Layout>
      <div className="flex flex-col">
        <h1 className="text-3xl font-bold mb-6">
          Chat Jurídico
        </h1>

        <Card className="flex flex-col h-[calc(100dvh-10rem)] sm:h-[calc(100dvh-9rem)] lg:h-[calc(100dvh-8rem)]">
          <CardHeader className="border-b">
            <div className="flex items-center justify-between">
              <CardTitle className="text-lg">
                Consultoria Jurídica
              </CardTitle>
              <Button
                variant={chatAtivo.iaAtiva ? "outline" : "secondary"}
                size="sm"
                disabled={togglingIA}
                onClick={async () => {
                  setTogglingIA(true);
                  try {
                    await togglearIA();
                  } finally {
                    setTogglingIA(false);
                  }
                }}
                className="flex items-center gap-2"
              >
                {chatAtivo.iaAtiva ? (
                  <>
                    <Bot size={16} />
                    IA ativa
                  </>
                ) : (
                  <>
                    <BotOff size={16} />
                    IA desativada
                  </>
                )}
              </Button>
            </div>
          </CardHeader>

          {/* Mensagens */}
          <CardContent
            ref={containerRef}
            onScroll={handleScroll}
            className="flex-1 overflow-y-auto p-4 space-y-4"
          >
            {mensagens.map((mensagem, index) => {
                  const isCliente =
                    mensagem.tipo === "USUARIO" &&
                    user?.id !== undefined &&
                    mensagem.usuarioId === user.id;

              return (
                <div
                  key={`${mensagem.id}-${index}`}
                  className={`flex gap-3 ${
                    isCliente ? "flex-row-reverse" : ""
                  }`}
                >
                  {/* Avatar */}
                  <div
                    className={`w-10 h-10 rounded-full flex items-center justify-center ${
                      isCliente
                        ? "bg-primary text-primary-foreground"
                        : "bg-accent text-accent-foreground"
                    }`}
                  >
                    {isCliente ? (
                      <User size={20} />
                    ) : (
                      <Bot size={20} />
                    )}
                  </div>

                  {/* Bubble */}
                  <div
                    className={`min-w-0 max-w-[85%] break-words rounded-lg p-4 sm:max-w-[70%] ${
                      isCliente
                        ? "bg-primary text-primary-foreground"
                        : "bg-secondary"
                    }`}
                  >
                    <MessageText text={mensagem.conteudo || ""} />
                    <MessageAttachments anexos={mensagem.anexos} />

                    {mensagem.dataCriacao && (
                      <p className="text-xs mt-2 opacity-70">
                        {new Date(
                          mensagem.dataCriacao
                        ).toLocaleTimeString("pt-BR", {
                          hour: "2-digit",
                          minute: "2-digit",
                        })}
                      </p>
                    )}
                  </div>
                </div>
              );
            })}

            {carregandoMais && (
              <p className="text-center text-sm text-muted-foreground py-2">
                Carregando mensagens antigas...
              </p>
            )}

            <div ref={bottomRef} />
          </CardContent>

          {/* Input */}
          <div className="border-t p-4">
            <div className="space-y-2">
              <AttachmentPicker
                files={selectedFiles}
                onChange={setSelectedFiles}
                disabled={sendingMessage}
              />

              <div className="flex gap-2">
              <Textarea
                value={newMessage}
                onChange={(e) =>
                  setNewMessage(e.target.value)
                }
                placeholder="Digite sua mensagem..."
                rows={3}
                disabled={sendingMessage}
                onKeyDown={(e) => {
                  if (
                    e.key === "Enter" &&
                    !e.shiftKey
                  ) {
                    e.preventDefault();
                    handleSend();
                  }
                }}
              />

              <Button
                onClick={handleSend}
                size="icon"
                disabled={sendingMessage || (!newMessage.trim() && selectedFiles.length === 0)}
              >
                {sendingMessage ? (
                  <Loader2 size={20} className="animate-spin" />
                ) : (
                  <Send size={20} />
                )}
              </Button>
              </div>
            </div>
          </div>
        </Card>
      </div>
    </Layout>
  );
}
