import { useNavigate } from 'react-router-dom';
import { ChatsList } from '@/components/chat/ChatsList';
import { ChatResponse } from '@/types/chatResponse';

export default function AdvogadoChats() {
  const navigate = useNavigate();

  const handleAbrirChat = (chat: ChatResponse) => {
    navigate('/advogado/chat-view', {
      state: {
        chatId: chat.chat.id,
        clienteId: chat.clienteId,
        clienteUsuarioId: chat.clienteUsuarioId ?? null,
        clienteNome: chat.clienteNome,
        status: chat.status,
        iaAtiva: chat.iaAtiva,
      },
    });
  };

  return (
    <ChatsList
      titulo="Chats"
      subtitulo="Visualize e responda às conversas dos clientes"
      onAbrirChat={handleAbrirChat}
    />
  );
}
