import { useEffect, useRef } from 'react';
import SockJS from 'sockjs-client';
import Stomp, { Client } from 'stompjs';
import { toast } from 'sonner';
import { getApiBaseURL } from '@/lib/config';

interface UseWebSocketChatOptions {
  chatId: number | null;
  onMensagemRecebida: () => void;
}

export function useWebSocketChat({ chatId, onMensagemRecebida }: UseWebSocketChatOptions) {
  const stompClientRef = useRef<Client | null>(null);
  const onMensagemRecebidaRef = useRef(onMensagemRecebida);

  useEffect(() => {
    onMensagemRecebidaRef.current = onMensagemRecebida;
  });

  useEffect(() => {
    if (!chatId) return;

    const socket = new SockJS(`${getApiBaseURL()}/build-chat`, null, {
      transports: ['websocket', 'xhr-streaming', 'xhr-polling'],
    });
    const stomp = Stomp.over(socket);
    stomp.debug = () => {};

    stomp.connect(
      {},
      () => {
        stomp.subscribe(`/topics/chat/${chatId}`, () => {
          onMensagemRecebidaRef.current();
        });
      },
      (err) => {
        console.warn(`Erro WebSocket chat ${chatId}:`, err);
      }
    );

    stompClientRef.current = stomp;

    return () => {
      stompClientRef.current?.disconnect(() => {});
      stompClientRef.current = null;
    };
  }, [chatId]);

  const enviarMensagem = (texto: string): boolean => {
    if (!texto.trim() || !chatId) return false;

    if (!stompClientRef.current) {
      toast.error('WebSocket não conectado');
      return false;
    }

    try {
      stompClientRef.current.send(
        `/advocacy-chat/new-message/${chatId}`,
        {},
        JSON.stringify({ message: texto, chatId, gpt: false })
      );
      return true;
    } catch {
      toast.error('Erro ao enviar mensagem');
      return false;
    }
  };

  return { enviarMensagem };
}
