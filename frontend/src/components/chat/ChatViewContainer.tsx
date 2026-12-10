import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Layout } from '@/components/Layout';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Textarea } from '@/components/ui/textarea';
import { Badge } from '@/components/ui/badge';
import { Bot, BotOff, Send, ArrowLeft, User, Loader2 } from 'lucide-react';
import { toast } from 'sonner';
import { toggleIaChat } from '@/services/ChatService';
import { enviarMensagemChat } from '@/services/MessagemService';
import { useWebSocketChat } from '@/hooks/useWebSocketChat';
import { useInfiniteMessages } from '@/hooks/useInfiniteMessages';
import { MessageText } from '@/components/chat/MessageText';
import { AttachmentPicker } from '@/components/chat/AttachmentPicker';
import { MessageAttachments } from '@/components/chat/MessageAttachments';

interface ChatViewContainerProps {
  chatId: number | null;
  clienteNome: string;
  status: string | null;
  iaAtiva: boolean;
  voltarPath: string;
  clienteUsuarioId?: number | null;
  loggedInUserId?: number | null;
}

export function ChatViewContainer({
  chatId,
  clienteNome,
  status,
  iaAtiva: iaAtivaInicial,
  voltarPath,
  clienteUsuarioId = null,
  loggedInUserId = null,
}: ChatViewContainerProps) {
  const navigate = useNavigate();
  const [novaMensagem, setNovaMensagem] = useState('');
  const [selectedFiles, setSelectedFiles] = useState<File[]>([]);
  const [sendingMessage, setSendingMessage] = useState(false);
  const [iaAtiva, setIaAtiva] = useState(iaAtivaInicial);
  const [alterandoIA, setAlterandoIA] = useState(false);

  const { mensagens, carregando, carregandoMais, containerRef, bottomRef, handleScroll, recarregar } =
    useInfiniteMessages({ chatId, clienteUsuarioId, loggedInUserId });

  useWebSocketChat({ chatId, onMensagemRecebida: recarregar });

  const handleEnviar = async () => {
    if (!chatId || sendingMessage || (!novaMensagem.trim() && selectedFiles.length === 0)) return;

    setSendingMessage(true);
    try {
      await enviarMensagemChat(chatId, novaMensagem, selectedFiles);
      setNovaMensagem('');
      setSelectedFiles([]);
      recarregar();
    } catch {
      toast.error('Erro ao enviar mensagem');
    } finally {
      setSendingMessage(false);
    }
  };

  const handleToggleIA = async () => {
    if (!chatId) return;
    setAlterandoIA(true);
    try {
      const novoValor = await toggleIaChat(chatId);
      setIaAtiva(novoValor);
      toast.success(novoValor ? 'IA ativada para o cliente' : 'IA desativada para o cliente');
    } catch {
      toast.error('Erro ao alternar IA do chat');
    } finally {
      setAlterandoIA(false);
    }
  };

  if (!chatId) {
    return (
      <Layout>
        <div className="text-center py-12">
          <h2 className="text-2xl font-bold mb-4">Chat não encontrado</h2>
          <Button onClick={() => navigate(voltarPath)}>Voltar</Button>
        </div>
      </Layout>
    );
  }

  if (carregando) {
    return (
      <Layout>
        <div className="text-center py-12">
          <h2 className="text-2xl font-bold mb-4">Carregando chat...</h2>
        </div>
      </Layout>
    );
  }

  return (
    <Layout>
      <div className="flex flex-col gap-4">
        <Button variant="outline" className="self-start" onClick={() => navigate(voltarPath)}>
          <ArrowLeft className="mr-2" size={16} />
          Voltar
        </Button>

        <Card className="flex flex-col h-[calc(100dvh-9rem)] sm:h-[calc(100dvh-8rem)] lg:h-[calc(100dvh-7rem)]">
          <CardHeader className="border-b">
            <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
              <CardTitle className="text-lg flex items-center gap-2">
                <User size={20} />
                {clienteNome}
              </CardTitle>
              <div className="flex flex-wrap items-center gap-2">
                <Button
                  variant={iaAtiva ? 'outline' : 'secondary'}
                  size="sm"
                  disabled={alterandoIA}
                  onClick={handleToggleIA}
                >
                  {iaAtiva ? (
                    <>
                      <BotOff size={16} />
                      Desligar IA
                    </>
                  ) : (
                    <>
                      <Bot size={16} />
                      Ligar IA
                    </>
                  )}
                </Button>
                <Badge variant={status === 'open' ? 'default' : 'secondary'}>
                  {status === 'open' ? 'Aberto' : 'Fechado'}
                </Badge>
              </div>
            </div>
          </CardHeader>

          <CardContent
            ref={containerRef}
            onScroll={handleScroll}
            className="flex-1 overflow-y-auto p-4 space-y-4"
          >
            {carregandoMais && (
              <p className="text-center text-sm text-muted-foreground py-2">
                Carregando mensagens antigas...
              </p>
            )}
            {mensagens.length === 0 ? (
              <div className="text-center text-muted-foreground py-8">
                Nenhuma mensagem ainda. Comece a conversa!
              </div>
            ) : (
              mensagens.map((msg, index) => (
                <div
                  key={`${msg.id}-${index}`}
                  className={`flex gap-3 ${msg.isStaff ? 'flex-row-reverse' : ''}`}
                >
                  <div
                    className={`flex-shrink-0 w-10 h-10 rounded-full flex items-center justify-center ${
                      msg.isStaff
                        ? 'bg-primary text-primary-foreground'
                        : 'bg-accent text-accent-foreground'
                    }`}
                  >
                    {msg.isStaff ? 'A' : 'C'}
                  </div>
                  <div
                    className={`min-w-0 max-w-[85%] break-words rounded-lg p-4 sm:max-w-[70%] ${
                      msg.isStaff ? 'bg-primary text-primary-foreground' : 'bg-secondary'
                    }`}
                  >
                    <MessageText text={msg.text} />
                    <MessageAttachments anexos={msg.attachments} />
                    <p className="text-xs mt-2 opacity-70">
                      {msg.timestamp.toLocaleTimeString('pt-BR', {
                        hour: '2-digit',
                        minute: '2-digit',
                      })}
                    </p>
                  </div>
                </div>
              ))
            )}
            <div ref={bottomRef} />
          </CardContent>

          <div className="border-t p-4">
            <div className="space-y-2">
              <AttachmentPicker
                files={selectedFiles}
                onChange={setSelectedFiles}
                disabled={sendingMessage}
              />

              <div className="flex gap-2">
              <Textarea
                value={novaMensagem}
                onChange={(e) => setNovaMensagem(e.target.value)}
                placeholder="Digite sua resposta..."
                className="resize-none"
                rows={3}
                disabled={sendingMessage}
                onKeyDown={(e) => {
                  if (e.key === 'Enter' && !e.shiftKey) {
                    e.preventDefault();
                    handleEnviar();
                  }
                }}
              />
              <Button
                onClick={handleEnviar}
                size="icon"
                className="self-end"
                disabled={sendingMessage || (!novaMensagem.trim() && selectedFiles.length === 0)}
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
