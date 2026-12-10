export type TipoMensagem = "USUARIO" | "SISTEMA" | "GPT";

export interface MensagemAnexo {
  id: number;
  nomeOriginal: string;
  mimeType: string;
  tamanho: number;
  dataEnvio: string;
}

export interface Mensagem {
  id: number;
  chatId: number;
  usuarioId: number;
  tipo: TipoMensagem;
  conteudo: string;
  analiseAnexos?: string | null;
  anexos?: MensagemAnexo[];
  dataCriacao: string;
}
