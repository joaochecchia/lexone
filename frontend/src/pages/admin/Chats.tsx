import { useNavigate } from 'react-router-dom';
import { ChatsList } from '@/components/chat/ChatsList';
import { ChatResponse } from '@/types/chatResponse';

export default function AdminChats() {
  const navigate = useNavigate();

  const handleAbrirChat = (chat: ChatResponse) => {
    navigate(
      `/admin/chat-view?chatId=${chat.chat.id}&clienteId=${chat.clienteId}&clienteNome=${encodeURIComponent(chat.clienteNome)}&status=${chat.status ?? ''}&iaAtiva=${chat.iaAtiva}`
    );
  };

  return (
    <ChatsList
      titulo="Gerenciar Chats"
      subtitulo="Visualize e responda às conversas dos clientes"
      onAbrirChat={handleAbrirChat}
    />
  );
}
