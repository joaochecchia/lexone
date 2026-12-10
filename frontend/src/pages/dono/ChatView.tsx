import { useLocation } from 'react-router-dom';
import { ChatViewContainer } from '@/components/chat/ChatViewContainer';
import { useAuth } from '@/contexts/AuthContext';

interface LocationState {
  chatId: number;
  clienteNome: string;
  status: string;
  clienteUsuarioId: number | null;
  iaAtiva?: boolean;
}

export default function DonoChatView() {
  const { state } = useLocation() as { state: LocationState | null };
  const { user } = useAuth();

  return (
    <ChatViewContainer
      chatId={state?.chatId ?? null}
      clienteNome={state?.clienteNome ?? 'Cliente'}
      status={state?.status ?? null}
      iaAtiva={state?.iaAtiva ?? true}
      voltarPath="/dono/chats"
      clienteUsuarioId={state?.clienteUsuarioId ?? null}
      loggedInUserId={user?.id ?? null}
    />
  );
}
