import { useSearchParams } from 'react-router-dom';
import { ChatViewContainer } from '@/components/chat/ChatViewContainer';

export default function AdminChatView() {
  const [searchParams] = useSearchParams();
  const chatIdRaw = Number(searchParams.get('chatId'));
  const chatId = chatIdRaw > 0 ? chatIdRaw : null;
  const clienteNome = searchParams.get('clienteNome') || 'Cliente';
  const status = searchParams.get('status');
  const iaAtiva = searchParams.get('iaAtiva') !== 'false';

  return (
    <ChatViewContainer
      chatId={chatId}
      clienteNome={clienteNome}
      status={status}
      iaAtiva={iaAtiva}
      voltarPath="/admin/chats"
    />
  );
}
