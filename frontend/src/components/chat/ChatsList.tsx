import { useEffect, useState } from 'react';
import { Layout } from '@/components/Layout';
import { Card, CardContent } from '@/components/ui/card';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Bot, BotOff, MessageSquare, Clock } from 'lucide-react';
import { toast } from 'sonner';
import { getAllChats, toggleIaChat } from '@/services/ChatService';
import { ChatResponse } from '@/types/chatResponse';

const ordenarChatsPorIa = (lista: ChatResponse[]) =>
  [...lista].sort((a, b) => Number(b.iaAtiva === false) - Number(a.iaAtiva === false));

interface ChatsListProps {
  titulo: string;
  subtitulo?: string;
  onAbrirChat: (chat: ChatResponse) => void;
}

export function ChatsList({ titulo, subtitulo, onAbrirChat }: ChatsListProps) {
  const [chats, setChats] = useState<ChatResponse[]>([]);
  const [carregando, setCarregando] = useState(true);
  const [alterandoChatId, setAlterandoChatId] = useState<number | null>(null);

  useEffect(() => {
    getAllChats()
      .then((data) => setChats(ordenarChatsPorIa(data)))
      .catch(() => toast.error('Erro ao carregar chats'))
      .finally(() => setCarregando(false));
  }, []);

  const handleToggleIa = async (chatId: number) => {
    setAlterandoChatId(chatId);
    try {
      const novoValor = await toggleIaChat(chatId);
      setChats((prev) =>
        ordenarChatsPorIa(
          prev.map((item) =>
            item.chat.id === chatId
              ? { ...item, iaAtiva: novoValor, chat: { ...item.chat, iaAtiva: novoValor } }
              : item
          )
        )
      );
      toast.success(novoValor ? 'IA ativada para o cliente' : 'IA desativada para o cliente');
    } catch {
      toast.error('Erro ao alternar IA do chat');
    } finally {
      setAlterandoChatId(null);
    }
  };

  return (
    <Layout>
      <div className="space-y-6">
        <div>
          <h1 className="text-3xl font-bold mb-2">{titulo}</h1>
          {subtitulo && <p className="text-muted-foreground">{subtitulo}</p>}
        </div>

        {carregando ? (
          <p className="text-muted-foreground">Carregando...</p>
        ) : (
          <div className="grid gap-4">
            {chats.length === 0 ? (
              <p className="text-muted-foreground text-center py-8">Nenhum chat encontrado</p>
            ) : (
              chats.map((chat) => (
                <Card
                  key={chat.chat.id}
                  className={`hover:shadow-md transition-shadow overflow-hidden ${!chat.iaAtiva ? 'border-orange-400' : ''}`}
                >
                  <CardContent className="pt-6">
                    <div className="flex flex-col gap-4 lg:flex-row lg:items-start lg:justify-between">
                      <div className="flex gap-4 flex-1 min-w-0">
                        <div className="p-3 bg-primary/10 rounded-full flex-shrink-0">
                          <MessageSquare className="text-primary" size={24} />
                        </div>
                        <div className="flex-1 min-w-0">
                          <div className="flex flex-wrap items-center gap-2 mb-1">
                            <h3 className="font-semibold text-lg truncate">{chat.clienteNome}</h3>
                            <Badge
                              variant={chat.status === 'open' ? 'default' : 'secondary'}
                              className="flex-shrink-0"
                            >
                              {chat.status === 'open' ? 'Aberto' : 'Fechado'}
                            </Badge>
                            {!chat.iaAtiva && (
                              <Badge
                                variant="outline"
                                className="flex-shrink-0 border-orange-400 text-orange-500 flex items-center gap-1"
                              >
                                <BotOff size={12} />
                                IA desativada
                              </Badge>
                            )}
                          </div>
                          <p className="text-sm text-muted-foreground truncate mb-2">
                            {chat.ultimaMensagem || 'Sem mensagens ainda'}
                          </p>
                          <div className="flex items-center gap-2 text-xs text-muted-foreground">
                            <Clock size={14} />
                            <span>
                              {chat.dataUltimaMensagem
                                ? new Date(chat.dataUltimaMensagem).toLocaleString('pt-BR')
                                : '-'}
                            </span>
                          </div>
                        </div>
                      </div>
                      <div className="flex flex-wrap gap-2 flex-shrink-0">
                        <Button
                          variant={chat.iaAtiva ? 'outline' : 'secondary'}
                          disabled={alterandoChatId === chat.chat.id}
                          onClick={() => handleToggleIa(chat.chat.id)}
                        >
                          {chat.iaAtiva ? (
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
                        <Button onClick={() => onAbrirChat(chat)}>Abrir Chat</Button>
                      </div>
                    </div>
                  </CardContent>
                </Card>
              ))
            )}
          </div>
        )}
      </div>
    </Layout>
  );
}
