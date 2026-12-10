import { useState, useEffect, useRef, RefObject } from 'react';
import { toast } from 'sonner';
import { getMensagem } from '@/services/MessagemService';
import { Mensagem, MensagemAnexo } from '@/types/mensagens';

export interface ChatMessage {
  id: number;
  text: string;
  attachments: MensagemAnexo[];
  isStaff: boolean;
  timestamp: Date;
}

function converterMensagem(
  msg: Mensagem,
  clienteUsuarioId: number | null,
  loggedInUserId: number | null
): ChatMessage {
  let isStaff: boolean;
  if (msg.tipo === 'GPT' || msg.tipo === 'SISTEMA') {
    isStaff = true;
  } else if (clienteUsuarioId !== null) {
    isStaff = msg.usuarioId !== clienteUsuarioId;
  } else {
    isStaff = loggedInUserId !== null && msg.usuarioId === loggedInUserId;
  }

  return {
    id: msg.id,
    text: msg.conteudo || '',
    attachments: msg.anexos ?? [],
    isStaff,
    timestamp: msg.dataCriacao ? new Date(msg.dataCriacao) : new Date(),
  };
}

interface UseInfiniteMessagesOptions {
  chatId: number | null;
  clienteUsuarioId: number | null;
  loggedInUserId: number | null;
}

interface UseInfiniteMessagesResult {
  mensagens: ChatMessage[];
  carregando: boolean;
  carregandoMais: boolean;
  containerRef: RefObject<HTMLDivElement>;
  bottomRef: RefObject<HTMLDivElement>;
  handleScroll: () => void;
  recarregar: () => void;
}

export function useInfiniteMessages({
  chatId,
  clienteUsuarioId,
  loggedInUserId,
}: UseInfiniteMessagesOptions): UseInfiniteMessagesResult {
  const [mensagens, setMensagens] = useState<ChatMessage[]>([]);
  const [carregando, setCarregando] = useState(true);
  const [carregandoMais, setCarregandoMais] = useState(false);
  const [pagina, setPagina] = useState(0);
  const [temMais, setTemMais] = useState(true);

  const containerRef = useRef<HTMLDivElement>(null);
  const bottomRef = useRef<HTMLDivElement>(null);
  const primeiraCarregaRef = useRef(true);
  const fixarNoFundoRef = useRef(true);
  const carregandoMaisRef = useRef(false);
  const carregandoPaginaRef = useRef(false);
  const paginaRef = useRef(0);
  const clienteUsuarioIdRef = useRef(clienteUsuarioId);
  const loggedInUserIdRef = useRef(loggedInUserId);

  useEffect(() => {
    clienteUsuarioIdRef.current = clienteUsuarioId;
  }, [clienteUsuarioId]);

  useEffect(() => {
    loggedInUserIdRef.current = loggedInUserId;
  }, [loggedInUserId]);

  const carregarMensagens = async (targetPage = 0) => {
    if (!chatId) {
      setCarregando(false);
      return;
    }
    if (carregandoPaginaRef.current) return;
    carregandoPaginaRef.current = true;

    if (targetPage > 0) setCarregandoMais(true);

    try {
      const msgs = await getMensagem(chatId, targetPage);
      const convertidas = msgs.map((msg) =>
        converterMensagem(msg, clienteUsuarioIdRef.current, loggedInUserIdRef.current)
      );

      setTemMais(msgs.length > 0);

      if (targetPage === 0) {
        setMensagens(convertidas);
      } else {
        setMensagens((prev) => {
          const ids = new Set(prev.map((m) => m.id));
          return [...convertidas.filter((m) => !ids.has(m.id)), ...prev];
        });
      }
    } catch {
      toast.error('Erro ao carregar mensagens');
    } finally {
      carregandoPaginaRef.current = false;
      setCarregandoMais(false);
      setCarregando(false);
    }
  };

  useEffect(() => {
    primeiraCarregaRef.current = true;
    paginaRef.current = 0;
    setPagina(0);
    setTemMais(true);
    carregarMensagens(0);
  }, [chatId]);

  useEffect(() => {
    if (primeiraCarregaRef.current) {
      bottomRef.current?.scrollIntoView({ behavior: 'auto' });
      primeiraCarregaRef.current = false;
      return;
    }
    if (fixarNoFundoRef.current) {
      bottomRef.current?.scrollIntoView({ behavior: 'smooth' });
    }
  }, [mensagens]);

  const handleScroll = async () => {
    const container = containerRef.current;
    if (!container || !chatId) return;

    const LIMIAR_FUNDO = 80;
    const LIMIAR_TOPO = 20;

    fixarNoFundoRef.current =
      container.scrollHeight - container.scrollTop - container.clientHeight < LIMIAR_FUNDO;

    if (
      container.scrollTop <= LIMIAR_TOPO &&
      temMais &&
      !carregandoMais &&
      !carregandoMaisRef.current
    ) {
      carregandoMaisRef.current = true;
      const proximaPagina = paginaRef.current + 1;
      paginaRef.current = proximaPagina;
      const alturaAnterior = container.scrollHeight;

      setPagina(proximaPagina);
      await carregarMensagens(proximaPagina);

      requestAnimationFrame(() => {
        const containerAtualizado = containerRef.current;
        if (!containerAtualizado) return;
        containerAtualizado.scrollTop = containerAtualizado.scrollHeight - alturaAnterior;
        carregandoMaisRef.current = false;
      });
    }
  };

  const recarregar = () => {
    fixarNoFundoRef.current = true;
    carregarMensagens(0);
  };

  return {
    mensagens,
    carregando,
    carregandoMais,
    containerRef,
    bottomRef,
    handleScroll,
    recarregar,
  };
}
