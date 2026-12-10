import React, {
  createContext,
  useContext,
  useEffect,
  useRef,
  useState,
  ReactNode,
} from "react";

import { Chat } from "@/types/Chat";
import { Mensagem } from "@/types/mensagens";

import { getAllChatsByClienteId, toggleIaChat } from "@/services/ChatService";
import { enviarMensagemChat, getMensagem } from "@/services/MessagemService";

import SockJS from "sockjs-client";
import Stomp, { Client } from "stompjs";
import { getApiBaseURL } from "@/lib/config";

interface ChatContextType {
  chats: Chat[] | null;
  chatAtivo: Chat | null;
  setChatAtivo: React.Dispatch<React.SetStateAction<Chat | null>>;
  mensagens: Mensagem[];
  loading: boolean;
  page: number;
  setPage: React.Dispatch<React.SetStateAction<number>>;
  hasMoreMensagens: boolean;
  carregandoMais: boolean;
  carregarMensagens: (chatId: number, page?: number) => Promise<void>;
  enviarMensagem: (conteudo: string, arquivos?: File[]) => Promise<boolean>;
  togglearIA: () => Promise<void>;
}

const ChatContext = createContext<ChatContextType | undefined>(undefined);

export const ChatProvider = ({ children }: { children: ReactNode }) => {
  const [chats, setChats] = useState<Chat[] | null>(null);
  const [chatAtivo, setChatAtivo] = useState<Chat | null>(null);
  const [mensagens, setMensagens] = useState<Mensagem[]>([]);
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [hasMoreMensagens, setHasMoreMensagens] = useState(true);
  const [carregandoMais, setCarregandoMais] = useState(false);

  const stompClientRef = useRef<Client | null>(null);
  const carregamentoEmAndamentoRef = useRef(false);

  useEffect(() => {
    const init = async () => {
      try {
        const chatsData = await getAllChatsByClienteId();
        setChats(chatsData);

        if (!chatsData || !chatsData.length) return;

        setChatAtivo(chatsData[0]);
        try {
          await carregarMensagens(chatsData[0].id, 0);
        } catch {
          const chatsFiltrados = chatsData.filter((c) => c.id !== chatsData[0].id);
          setChats(chatsFiltrados);

          if (chatsFiltrados.length > 0) {
            setChatAtivo(chatsFiltrados[0]);
            await carregarMensagens(chatsFiltrados[0].id, 0);
          } else {
            setChatAtivo(null);
            setMensagens([]);
          }
        }
      } catch (e) {
        console.error("Erro ao iniciar chat", e);
      } finally {
        setLoading(false);
      }
    };

    init();
  }, []);

  useEffect(() => {
    if (!chatAtivo) {
      setMensagens([]);
      setPage(0);
      setHasMoreMensagens(false);
      return;
    }

    setPage(0);
    carregarMensagens(chatAtivo.id, 0);
  }, [chatAtivo?.id]);

  useEffect(() => {
    if (!chatAtivo) return;

    const socket = new SockJS(`${getApiBaseURL()}/build-chat`, null, { transports: ["websocket", "xhr-streaming", "xhr-polling"] });
    const stomp = Stomp.over(socket);
    stomp.debug = () => {};

    const currentChatId = chatAtivo.id;

    stomp.connect(
      {},
      () => {
        stomp.subscribe(`/topics/chat/${currentChatId}`, () => {
          carregarMensagens(currentChatId, 0);
        });
      },
      (error) => {
        console.warn(`Erro WebSocket para chat ${currentChatId}:`, error);
      }
    );

    stompClientRef.current = stomp;

    return () => {
      stompClientRef.current?.disconnect(() => {});
      stompClientRef.current = null;
    };
  }, [chatAtivo?.id]);

  const carregarMensagens = async (chatId: number, novaPage = page) => {
    if (carregamentoEmAndamentoRef.current && novaPage > 0) return;
    carregamentoEmAndamentoRef.current = true;
    setCarregandoMais(novaPage > 0);

    try {
      const novas = await getMensagem(chatId, novaPage);
      setHasMoreMensagens(novas.length > 0);
      if (novaPage === 0) {
        setMensagens(novas);
      } else {
        setMensagens((prev) => {
          const ids = new Set(prev.map((m) => m.id));
          const novasSemDuplicidade = novas.filter((m) => !ids.has(m.id));
          return [...novasSemDuplicidade, ...prev];
        });
      }
    } catch {
      console.warn(`Chat ${chatId} não encontrado ao carregar mensagens`);
      if (chats) {
        const filtrados = chats.filter((c) => c.id !== chatId);
        setChats(filtrados);

        if (chatAtivo?.id === chatId) {
          if (filtrados.length > 0) {
            setChatAtivo(filtrados[0]);
            await carregarMensagens(filtrados[0].id, 0);
          } else {
            setChatAtivo(null);
            setMensagens([]);
          }
        }
      }
    } finally {
      carregamentoEmAndamentoRef.current = false;
      setCarregandoMais(false);
    }
  };

  const enviarMensagem = async (conteudo: string, arquivos: File[] = []) => {
    if (!chatAtivo) return false;

    try {
      await enviarMensagemChat(chatAtivo.id, conteudo, arquivos);
      await carregarMensagens(chatAtivo.id, 0);
      return true;
    } catch (error) {
      console.error("Erro ao enviar mensagem", error);
      return false;
    }
  };

  const togglearIA = async () => {
    if (!chatAtivo) return;
    const novoValor = await toggleIaChat(chatAtivo.id);
    setChatAtivo((prev) => prev ? { ...prev, iaAtiva: novoValor } : prev);
    setChats((prev) =>
      prev
        ? prev.map((c) => (c.id === chatAtivo.id ? { ...c, iaAtiva: novoValor } : c))
        : prev
    );
  };

  return (
    <ChatContext.Provider
      value={{
        chats,
        chatAtivo,
        setChatAtivo,
        mensagens,
        loading,
        page,
        setPage,
        hasMoreMensagens,
        carregandoMais,
        carregarMensagens,
        enviarMensagem,
        togglearIA,
      }}
    >
      {children}
    </ChatContext.Provider>
  );
};

export const useChat = () => {
  const ctx = useContext(ChatContext);
  if (!ctx) throw new Error("useChat deve ser usado dentro de ChatProvider");
  return ctx;
};
