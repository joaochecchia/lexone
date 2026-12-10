import { useNavigate } from 'react-router-dom';
import { ChatsList } from '@/components/chat/ChatsList';
import { ChatResponse } from '@/types/chatResponse';

export default function DonoChats() {
  const navigate = useNavigate();

  const handleAbrirChat = (chat: ChatResponse) => {
    navigate('/dono/chat-view', {
      state: {
        chatId: chat.chat.id,
        clienteNome: chat.clienteNome,
        status: chat.status,
        clienteUsuarioId: chat.clienteUsuarioId ?? null,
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
