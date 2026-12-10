import { useState, useEffect } from 'react';
import { useLocation } from 'react-router-dom';
import { Layout } from '@/components/Layout';
import { ChatViewContainer } from '@/components/chat/ChatViewContainer';
import { getAllChats } from '@/services/ChatService';
import { getClienteById } from '@/services/ClienteService';
import { useAuth } from '@/contexts/AuthContext';

interface LocationState {
  chatId: number;
  clienteId: number;
  clienteUsuarioId: number | null;
  clienteNome: string;
  status: string;
  iaAtiva?: boolean;
}

export default function AdvogadoChatView() {
  const { state } = useLocation() as { state: LocationState | null };
  const { user } = useAuth();
  const [clienteUsuarioId, setClienteUsuarioId] = useState<number | null>(null);
  const [resolvido, setResolvido] = useState(false);

  useEffect(() => {
    const resolver = async () => {
      const fromState = state?.clienteUsuarioId;
      if (fromState && fromState > 0) {
        setClienteUsuarioId(fromState);
        setResolvido(true);
        return;
      }

      let clienteId = state?.clienteId ?? null;
      if (!clienteId && state?.chatId) {
        try {
          const chats = await getAllChats();
          const chatAtual = chats.find((c) => c.chat.id === state.chatId);
          clienteId = chatAtual?.clienteId ?? null;
        } catch {
          clienteId = null;
        }
      }

      if (clienteId) {
        try {
          const cliente = await getClienteById(clienteId);
          setClienteUsuarioId(cliente?.usuarioId ?? null);
        } catch {
          setClienteUsuarioId(null);
        }
      }

      setResolvido(true);
    };

    resolver();
  }, [state?.chatId, state?.clienteId, state?.clienteUsuarioId]);

  if (!resolvido) {
    return (
      <Layout>
        <div className="text-center py-12">
          <h2 className="text-2xl font-bold mb-4">Carregando chat...</h2>
        </div>
      </Layout>
    );
  }

  return (
    <ChatViewContainer
      chatId={state?.chatId ?? null}
      clienteNome={state?.clienteNome ?? 'Cliente'}
      status={state?.status ?? null}
      iaAtiva={state?.iaAtiva ?? true}
      voltarPath="/advogado/chats"
      clienteUsuarioId={clienteUsuarioId}
      loggedInUserId={user?.id ?? null}
    />
  );
}
